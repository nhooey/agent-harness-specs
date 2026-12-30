{
  description = "Declarative data-only specification registry for coding-agent harnesses";

  inputs = {
    # Rolling channel shared across estate flakes so babashka and tools hit the binary cache.
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

    flake-parts = {
      url = "github:hercules-ci/flake-parts";
      inputs.nixpkgs-lib.follows = "nixpkgs";
    };

    systems.url = "github:nix-systems/default";
  };

  outputs =
    {
      flake-parts,
      systems,
      ...
    }@inputs:
    flake-parts.lib.mkFlake { inherit inputs; } {
      systems = import systems;

      imports = [
        flake-parts.flakeModules.partitions
      ];

      partitionedAttrs = {
        checks = "dev";
        devShells = "dev";
        formatter = "dev";
      };

      partitions.dev = {
        extraInputsFlake = ./dev;
        module = {
          imports = [ ./dev/flake-module.nix ];
        };
      };

      flake = {
        lib = {
          registryJsonPath = ./dist/registry.json;
          registry = builtins.fromJSON (builtins.readFile ./dist/registry.json);
        };
      };

      perSystem =
        {
          lib,
          pkgs,
          ...
        }:
        let
          malliClasspath = import ./nix/malli-classpath.nix { inherit lib pkgs; };

          schemaSrc = lib.fileset.toSource {
            root = ./.;
            fileset = lib.fileset.unions [
              ./bb.edn
              ./schemas
              ./scripts/export_schemas.clj
            ];
          };

          schemasPkg = pkgs.runCommand "agent-harness-specs-schemas" {
            nativeBuildInputs = [ pkgs.babashka ];
            BABASHKA_CLASSPATH = "${schemaSrc}:${schemaSrc}/scripts:${malliClasspath}";
          } ''bb -m export-schemas --out "$out"'';

          registryDataSrc = lib.fileset.toSource {
            root = ./.;
            fileset = lib.fileset.unions [
              ./canonical
              ./harnesses
              (lib.fileset.fileFilter (file: file.name == "results.yaml") ./experiments)
            ];
          };

          registryJsonPkg = pkgs.runCommand "agent-harness-specs-registry-json" {
            nativeBuildInputs = [
              pkgs.babashka
              pkgs.yq-go
            ];
            BABASHKA_CLASSPATH = "${./scripts}";
          } ''bb -m export-registry --root "${registryDataSrc}" --out "$out"'';

          registryPkg = pkgs.runCommand "agent-harness-specs-registry" { } ''
            mkdir -p "$out"
            cp -r --no-preserve=mode "${registryDataSrc}/canonical" "$out/canonical"
            cp -r --no-preserve=mode "${registryDataSrc}/harnesses" "$out/harnesses"
            if [ -d "${registryDataSrc}/experiments" ]; then
              cp -r --no-preserve=mode "${registryDataSrc}/experiments" "$out/experiments"
            fi
            cp -r --no-preserve=mode "${schemasPkg}" "$out/schemas"
            cp --no-preserve=mode "${registryJsonPkg}" "$out/registry.json"
          '';
        in
        {
          packages = {
            default = registryPkg;
            registry = registryPkg;
            registry-json = registryJsonPkg;
            schemas = schemasPkg;
          };
        };
    };
}
