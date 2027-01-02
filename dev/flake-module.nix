{ inputs, ... }:
{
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
      citena = inputs'.citena.packages.default;
      citenaCaptureAdapters = inputs'.citena.packages.citena-capture-adapters;
      citenaSchemas = inputs'.citena.packages.schemas;
      plans = inputs'.declarative-plans.packages.plans;
      sentencePerLine = inputs'.document-skills.packages.markdown-sentence-per-line;

      malliClasspath = import ../nix/malli-classpath.nix { inherit lib pkgs; };

      validationTools = [
        citena
        pkgs.babashka
        pkgs.check-jsonschema
        pkgs.yamllint
        pkgs.yq-go
      ];

      src = lib.fileset.toSource {
        root = ../.;
        fileset = lib.fileset.difference ../. (
          lib.fileset.unions [
            ../dev
            ../flake.nix
            ../flake.lock
            ../nix
          ]
        );
      };

      srcClasspath = "${src}:${src}/scripts:${src}/experiments/runner:${src}/test:${malliClasspath}";
    in
    {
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

        registry-json-drift =
          pkgs.runCommand "agent-harness-specs-registry-json-drift"
            {
              inherit src;
              nativeBuildInputs = [
                pkgs.babashka
                pkgs.check-jsonschema
                pkgs.diffutils
                pkgs.yq-go
              ];
              BABASHKA_CLASSPATH = srcClasspath;
            }
            ''
              bb -m export-registry --root "$src" --out "$TMPDIR/registry.json"
              diff -u "$src/dist/registry.json" "$TMPDIR/registry.json"
              bb -m export-schemas --out "$TMPDIR/schemas"
              check-jsonschema --quiet --schemafile "$TMPDIR/schemas/registry.schema.json" "$src/dist/registry.json"
              touch "$out"
            '';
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
          citenaCaptureAdapters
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
            help = "Update root and dev/ flake.lock inputs";
            command = "exec sh -c 'nix flake update && nix flake update --flake ./dev'";
          }

          # validation
          {
            category = "validation";
            name = "export-registry";
            help = "Compile YAML registry into dist/registry.json for IFD-free consumption";
            command = ''exec bb -m export-registry --root "$PRJ_ROOT" --out "$PRJ_ROOT/dist/registry.json"'';
          }
          {
            category = "validation";
            name = "snapshot-check";
            help = "Check candidate snapshot files offline against citena/snapshots/";
            command = ''exec citena snapshot check --project "$PRJ_ROOT/citena" "$@"'';
          }
          {
            category = "validation";
            name = "snapshot-fetch";
            help = "Fetch an upstream snapshot out-of-band via citena-capture-adapters";
            command = ''exec citena snapshot fetch --project "$PRJ_ROOT/citena" --capture-cmd git_file=citena-capture-git --capture-cmd vcs_file=citena-capture-git --capture-cmd github_issue=citena-capture-github --capture-cmd github_pr=citena-capture-github "$@"'';
          }
          {
            category = "validation";
            name = "snapshot-refresh";
            help = "Refresh pinned snapshots out-of-band via citena-capture-adapters";
            command = ''exec citena snapshot refresh --project "$PRJ_ROOT/citena" --capture-cmd git_file=citena-capture-git --capture-cmd vcs_file=citena-capture-git --capture-cmd github_issue=citena-capture-github --capture-cmd github_pr=citena-capture-github "$@"'';
          }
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
        settings.global.excludes = [
          ".envrc"
          "citena/snapshots/**"
        ];
        programs = {
          nixfmt.enable = true;
          rumdl-check.enable = true;
        };
        settings.formatter.markdown-sentence-per-line = {
          command = lib.getExe sentencePerLine;
          includes = [ "*.md" ];
        };
      };
    };
}
