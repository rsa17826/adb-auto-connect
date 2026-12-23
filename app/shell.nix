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
      android_sdk.accept_license = true; # accepts Google's SDK license
    };
  };
  lib = pkgs.lib;
  android = pkgs.androidenv.composeAndroidPackages {
    platformVersions = [ "34" ];
    buildToolsVersions = [ "34.0.0" ];
  };
  sdk = "${android.androidsdk}/libexec/android-sdk";
in
pkgs.mkShell {
  packages = with pkgs; [
    kotlin
    jdk17
    zip
    android-tools
  ];
  ANDROID_JAR = "${sdk}/platforms/android-34/android.jar";
  BUILD_TOOLS = "${sdk}/build-tools/34.0.0";
}
