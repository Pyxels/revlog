{
  description = "revlog";

  inputs = {
    nixpkgs.url = "https://channels.nixos.org/nixos-unstable/nixexprs.tar.zst";
    git-hooks = {
      url = "github:cachix/git-hooks.nix";
      inputs.nixpkgs.follows = "nixpkgs";
    };
  };

  outputs = {
    self,
    nixpkgs,
    git-hooks,
    ...
  }: let
    forAllSystems = f:
      nixpkgs.lib.genAttrs ["x86_64-linux" "aarch64-linux" "aarch64-darwin"]
      (system: f system nixpkgs.legacyPackages.${system});
  in {
    checks = forAllSystems (system: pkgs: {
      git-hooks = import ./nix/git-hooks.nix {inherit git-hooks system pkgs;};
      # The release step of WHATS-NEW.md with mawk (the awk of GitHub's Ubuntu runners) and gawk
      whats-new-release = pkgs.runCommand "whats-new-release" {} ''
        mkdir -p "$TMPDIR/bin"
        for awk in ${pkgs.mawk}/bin/mawk ${pkgs.gawk}/bin/gawk; do
          ln -sf "$awk" "$TMPDIR/bin/awk"
          PATH="$TMPDIR/bin:$PATH" sh ${./.github/whats-new-release-test.sh} ${./.github/whats-new-release.sh}
        done
        touch $out
      '';
    });

    devShells = forAllSystems (system: pkgs: {
      default = import ./nix/devshell.nix {
        inherit pkgs;
        git-hooks = self.checks.${system}.git-hooks;
        android-sdk = import ./nix/android.nix {inherit nixpkgs system;};
      };
    });

    packages = nixpkgs.lib.genAttrs ["x86_64-linux"] (system: {
      emulator = import ./nix/emulator.nix {inherit nixpkgs system;};
    });

    formatter = forAllSystems (_: pkgs: pkgs.alejandra);
  };
}
