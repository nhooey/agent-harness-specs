{
  description = "Development-only flake inputs for agent-harness-specs";

  inputs = {
    # Prefixed with `dev-` so `flake-parts` `partitions` (`inputs // extraInputs`)
    # never shadows the root flake's `nixpkgs`, `flake-parts`, or `systems`.
    dev-nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

    dev-flake-parts = {
      url = "github:hercules-ci/flake-parts";
      inputs.nixpkgs-lib.follows = "dev-nixpkgs";
    };

    dev-systems.url = "github:nix-systems/default";

    citena = {
      # Keep citena's own nixpkgs pin so citena-graal reuses its cached Nix store derivation.
      url = "github:nhooey/citena";
      inputs = {
        flake-parts.follows = "dev-flake-parts";
        systems.follows = "dev-systems";
      };
    };

    declarative-plans = {
      url = "github:nhooey/declarative-plans";
      inputs = {
        flake-parts.follows = "dev-flake-parts";
        nixpkgs.follows = "dev-nixpkgs";
        systems.follows = "dev-systems";
      };
    };

    devshell = {
      url = "github:numtide/devshell";
      inputs.nixpkgs.follows = "dev-nixpkgs";
    };

    document-skills = {
      url = "github:nhooey/document-skills";
      inputs = {
        flake-parts.follows = "dev-flake-parts";
        nixpkgs.follows = "dev-nixpkgs";
        systems.follows = "dev-systems";
      };
    };

    treefmt-nix = {
      url = "github:numtide/treefmt-nix";
      inputs.nixpkgs.follows = "dev-nixpkgs";
    };
  };

  outputs = _: { };
}
