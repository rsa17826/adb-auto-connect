let
  pkgs = import <nixpkgs> {
    config = {
      allowUnfree = false;
      allowUnfreePredicate =
        pkg:
        builtins.elem (lib.getName pkg) [
          "android-sdk-cmdline-tools"
          "android-sdk-platform-tools"
          "platform-tools"
          "android-sdk-tools"
          "tools"
          "android-sdk-build-tools"
          "build-tools"
          "android-sdk-platforms"
          "platforms"
          "cmake"
          "cmdline-tools"
        ];
      android_sdk.accept_license = true;
    };
  };
  lib = pkgs.lib;
  android = pkgs.androidenv.composeAndroidPackages {
    platformVersions = [ "34" ];
    buildToolsVersions = [ "35.0.0" ];
  };
  sdk = "${android.androidsdk}/libexec/android-sdk";
in
pkgs.mkShell {
  packages = with pkgs; [
    jdk17
    android-tools
  ];
  ANDROID_JAR = "${sdk}/platforms/android-34/android.jar";
  BUILD_TOOLS = "${sdk}/build-tools/35.0.0";
}
