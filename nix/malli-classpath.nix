{ lib, pkgs }:
let
  jars = [
    {
      name = "malli-0.20.4.jar";
      url = "https://repo.clojars.org/metosin/malli/0.20.4/malli-0.20.4.jar";
      hash = "sha256-iEAXd9gINr9al8uWgi/J3IsYgNiylivRevwL/IvuQ7o=";
    }
    {
      name = "dynaload-0.3.5.jar";
      url = "https://repo.clojars.org/borkdude/dynaload/0.3.5/dynaload-0.3.5.jar";
      hash = "sha256-CIfAzbmvzs18SW6iWKMuQ6py52bz8GMuG9D1JFyowkw=";
    }
    {
      name = "edamame-1.6.44.jar";
      url = "https://repo.clojars.org/borkdude/edamame/1.6.44/edamame-1.6.44.jar";
      hash = "sha256-Cn5djZEUa3vtbvWu/PMBA3beRyGutFyGQ5qHZ7+JKBA=";
    }
    {
      name = "fipp-0.6.29.jar";
      url = "https://repo.clojars.org/fipp/fipp/0.6.29/fipp-0.6.29.jar";
      hash = "sha256-22eJoDXAE84RqZHrOBiILWjUf6ap7uRiey4NnhvvBfI=";
    }
    {
      name = "arrangement-2.1.0.jar";
      url = "https://repo.clojars.org/mvxcvi/arrangement/2.1.0/arrangement-2.1.0.jar";
      hash = "sha256-83JROF0iDfiVHmjVJVq7UZetvL2PxrPT/KhyojOfOcg=";
    }
    {
      name = "core.rrb-vector-0.1.2.jar";
      url = "https://repo1.maven.org/maven2/org/clojure/core.rrb-vector/0.1.2/core.rrb-vector-0.1.2.jar";
      hash = "sha256-UfmOunss1C7jDzgmkl3N6HkRZ/dvcSMprlG4gkToE44=";
    }
  ];
in
lib.concatMapStringsSep ":" (
  jar:
  pkgs.fetchurl {
    inherit (jar) name url hash;
  }
) jars
