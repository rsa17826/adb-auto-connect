{
  inputs = {
    nixpkgs = {
      url = "https://channels.nixos.org/nixos-unstable/nixexprs.tar.zst";
    };
  };

  outputs =
    {
      self,
      nixpkgs,
    }:
    let
      pkgs = import nixpkgs {
        system = "x86_64-linux";
      };
    in
    {
      packages = {
        x86_64-linux = {
          default = pkgs.stdenv.mkDerivation {
            pname = "adb-auto-connect-server";
            version = "1";
            src = ./.;
            nativeBuildInputs = with pkgs; [
              makeWrapper
              wrapGAppsHook3
              gobject-introspection
            ];
            dontBuild = true;
            dontWrapGApps = true;
            installPhase = ''
              mkdir -p $out/share/adb-auto-connect-server
              cp -r . $out/share/adb-auto-connect-server
            '';
            postFixup = ''
              makeWrapper ${pkgs.python3}/bin/python $out/bin/adb-auto-connect-server \
                --add-flags $out/share/adb-auto-connect-server/main.py \
                "''${gappsWrapperArgs[@]}"
            '';
            meta = {
              mainProgram = "adb-auto-connect-server";
            };
          };
        };
      };
    };
}
