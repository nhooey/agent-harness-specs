{
  description = "Declarative data-only specification registry for coding-agent harnesses";

  inputs = {
    # Rolling channel shared with citena and the estate flakes so validation tools hit the binary cache.
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

    flake-parts = {
      url = "github:hercules-ci/flake-parts";
      inputs.nixpkgs-lib.follows = "nixpkgs";
    };

    systems.url = "github:nix-systems/default";

    citena = {
      # SSH transport authenticates Nix fetches with the developer's GitHub key.
      url = "git+ssh://git@github.com/nhooey/citena";
      inputs = {
        flake-parts.follows = "flake-parts";
        nixpkgs.follows = "nixpkgs";
        systems.follows = "systems";
      };
    };

    declarative-plans = {
      url = "github:nhooey/declarative-plans";
      inputs = {
        flake-parts.follows = "flake-parts";
        nixpkgs.follows = "nixpkgs";
        systems.follows = "systems";
      };
    };

    devshell = {
      url = "github:numtide/devshell";
      inputs.nixpkgs.follows = "nixpkgs";
    };

    document-skills = {
      url = "github:nhooey/document-skills";
      inputs = {
        flake-parts.follows = "flake-parts";
        nixpkgs.follows = "nixpkgs";
        systems.follows = "systems";
      };
    };

    treefmt-nix = {
      url = "github:numtide/treefmt-nix";
      inputs.nixpkgs.follows = "nixpkgs";
    };
  };

  outputs =
    inputs@{ flake-parts, ... }:
    flake-parts.lib.mkFlake { inherit inputs; } {
      systems = import inputs.systems;

      imports = [
        inputs.devshell.flakeModule
        inputs.treefmt-nix.flakeModule
      ];

      perSystem =
        {
          inputs',
          lib,
          pkgs,
          ...
        }:
        let
          citena = inputs'.citena.packages.citena;
          citenaSchemas = inputs'.citena.packages.schemas;
          plans = inputs'.declarative-plans.packages.plans;
          sentencePerLine = inputs'.document-skills.packages.markdown-sentence-per-line;

          malliDeps = [
            {
              name = "malli.jar";
              path = "metosin/malli";
            }
            {
              name = "dynaload.jar";
              path = "borkdude/dynaload";
            }
            {
              name = "edamame.jar";
              path = "borkdude/edamame";
            }
            {
              name = "fipp.jar";
              path = "fipp/fipp";
            }
            {
              name = "arrangement.jar";
              path = "mvxcvi/arrangement";
            }
            {
              name = "core.rrb-vector.jar";
              path = "org/clojure/core.rrb-vector";
            }
          ];

          malliLib = pkgs.runCommand "malli-bb-lib" { } ''
            mkdir -p "$out/share/java"
            ${lib.concatMapStringsSep "\n" (
              dep:
              ''cp -L "${citena.passthru.deps-cache}/.m2/repository/${dep.path}"/*/*.jar "$out/share/java/${dep.name}"''
            ) malliDeps}
          '';

          malliClasspath = lib.concatMapStringsSep ":" (dep: "${malliLib}/share/java/${dep.name}") malliDeps;

          sentencePerLineCheck = pkgs.writeShellApplication {
            name = "check-sentence-per-line";
            runtimeInputs = [
              pkgs.babashka
              sentencePerLine
            ];
            text = ''exec bb "${./scripts/check_sentence_per_line.clj}" "$@"'';
          };

          validationTools = [
            citena
            pkgs.babashka
            pkgs.check-jsonschema
            pkgs.yamllint
            pkgs.yq-go
          ];

          src = lib.fileset.toSource {
            root = ./.;
            fileset = lib.fileset.difference ./. (
              lib.fileset.unions [
                ./flake.nix
                ./flake.lock
              ]
            );
          };

          srcClasspath = "${src}:${src}/scripts:${src}/experiments/runner:${src}/test:${malliClasspath}";

          schemasPkg = pkgs.runCommand "agent-harness-specs-schemas" {
            inherit src;
            nativeBuildInputs = [ pkgs.babashka ];
            BABASHKA_CLASSPATH = srcClasspath;
          } ''bb -m export-schemas --out "$out"'';

          registryDataSrc = lib.fileset.toSource {
            root = ./.;
            fileset = lib.fileset.unions [
              ./canonical
              ./harnesses
              (lib.fileset.fileFilter (file: file.name == "results.yaml") ./experiments)
            ];
          };

          registryPkg = pkgs.runCommand "agent-harness-specs-registry" { } ''
            mkdir -p "$out"
            cp -r --no-preserve=mode "${registryDataSrc}/canonical" "$out/canonical"
            cp -r --no-preserve=mode "${registryDataSrc}/harnesses" "$out/harnesses"
            if [ -d "${registryDataSrc}/experiments" ]; then
              cp -r --no-preserve=mode "${registryDataSrc}/experiments" "$out/experiments"
            fi
            cp -r --no-preserve=mode "${schemasPkg}" "$out/schemas"
          '';
        in
        {
          packages = {
            default = registryPkg;
            registry = registryPkg;
            schemas = schemasPkg;
          };

          checks = {
            registry = pkgs.runCommand "agent-harness-specs-registry" {
              inherit src;
              nativeBuildInputs = validationTools;
              CITENA_SCHEMAS = citenaSchemas;
              BABASHKA_CLASSPATH = srcClasspath;
            } ''bb -m registry.validate "$src" && touch "$out"'';

            tests = pkgs.runCommand "agent-harness-specs-tests" {
              inherit src;
              nativeBuildInputs = [ pkgs.babashka ];
              BABASHKA_CLASSPATH = srcClasspath;
            } ''bb -m registry-test && bb -m experiments-runner-test && touch "$out"'';

            plans = pkgs.runCommand "agent-harness-specs-plans" {
              inherit src;
              nativeBuildInputs = [ plans ];
            } ''plans -C "$src" check --strict && touch "$out"'';
          };

          devshells.default = {
            devshell = {
              name = "agent-harness-specs";
              motd = ''
                {bold}{14}agent-harness-specs{reset}: run {bold}menu{reset} to list commands.
              '';
            };

            env = [
              {
                name = "BABASHKA_CLASSPATH";
                eval = ''"$PRJ_ROOT:$PRJ_ROOT/scripts:$PRJ_ROOT/experiments/runner:$PRJ_ROOT/test:${malliClasspath}"'';
              }
              {
                name = "CITENA_SCHEMAS";
                value = "${citenaSchemas}";
              }
            ];

            packages = validationTools ++ [
              plans
              sentencePerLine
              pkgs.bashInteractive
              pkgs.rumdl
              pkgs.sqlite
              pkgs.tmux
            ];

            commands = [
              # maintenance
              {
                category = "maintenance";
                name = "update-flake";
                help = "Update flake.lock inputs";
                command = "exec nix flake update";
              }

              # validation
              {
                category = "validation";
                name = "export-schemas";
                help = "Export offline Draft 2020-12 JSON Schemas from Malli";
                command = ''exec bb -m export-schemas "$@"'';
              }
              {
                category = "validation";
                name = "plans-check";
                help = "Validate the declarative plan graph strictly";
                command = ''exec plans -C "$PRJ_ROOT" check --strict'';
              }
              {
                category = "validation";
                name = "run-experiments";
                help = "Run clean-room harness experiments (--dry-run by default recommended)";
                command = ''exec bb -m cli --root "$PRJ_ROOT" "$@"'';
              }
              {
                category = "validation";
                name = "tests";
                help = "Run Babashka unit tests for Malli schemas, validators, and experiment runner";
                command = "exec sh -c 'bb -m registry-test && bb -m experiments-runner-test'";
              }
              {
                category = "validation";
                name = "validate";
                help = "Run offline registry validation (Malli schemas, yamllint, citations, references, citena verify)";
                command = ''exec bb -m registry.validate "$PRJ_ROOT"'';
              }
            ];
          };

          treefmt = {
            projectRootFile = "flake.nix";
            settings.global.excludes = [ ".envrc" ];
            programs = {
              nixfmt.enable = true;
              rumdl-check.enable = true;
            };
            settings.formatter.markdown-sentence-per-line = {
              command = lib.getExe sentencePerLineCheck;
              includes = [ "*.md" ];
            };
          };
        };
    };
}
