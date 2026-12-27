#!/usr/bin/env bash
# Builds the MGS2 HD Recomp APK from your own disc. Ubuntu 24.04, also inside Windows (WSL).
#   ./build.sh "/path/to/MGS HD Collection disc 1.iso"
set -euo pipefail

say() { printf '\n\033[1;34m== %s\033[0m\n' "$*"; }
die() { printf '\n\033[1;31mStopped: %s\033[0m\n' "$*" >&2; exit 1; }

kit=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
disc=${1:-}
[ -n "$disc" ] || die 'give your disc image: ./build.sh "/path/to/disc1.iso"'
# A path copied from Windows, D:\Games\disc1.iso
if [[ "$disc" =~ ^[A-Za-z]:\\ ]] && command -v wslpath >/dev/null; then disc=$(wslpath "$disc"); fi
[ -e "$disc" ] || die "there is no file $disc"
disc=$(realpath "$disc")

[ "$(uname -m)" = x86_64 ] || die "this needs a 64 bit Intel or AMD computer."
. /etc/os-release
[ "${VERSION_ID:-}" = 24.04 ] || echo "Only tested on Ubuntu 24.04, this is ${PRETTY_NAME:-something else}."

work=${MGS2_WORK:-$HOME/mgs2-recomp-build}
mkdir -p "$work"
free=$(df -Pk "$work" | awk 'NR==2 {print int($4 / 1048576)}')
[ "$free" -ge 8 ] || die "it needs about 8 GB of free space in $work, there are $free."

say "1/5 Checking your disc (it is only read, never changed)"
command -v python3 >/dev/null || die "Python is missing: sudo apt install python3"
rm -rf "$work/programs"; mkdir -p "$work/programs"
(cd "$work/programs" && python3 -I "$kit/tools/check_disc.py" --only mgs2.xex "$disc") ||
  die "this disc has another version of MGS2 than the one this was made for, or it is a bad dump."

say "2/5 Tools from Ubuntu"
missing=()
for package in cmake ninja-build openjdk-17-jdk-headless unzip curl; do
  case $package in
    openjdk*) command -v javac >/dev/null || missing+=("$package") ;;
    ninja-build) command -v ninja >/dev/null || missing+=("$package") ;;
    *) command -v "$package" >/dev/null || missing+=("$package") ;;
  esac
done
if [ ${#missing[@]} -gt 0 ]; then
  echo "Installing: ${missing[*]} (asks for your Linux password)"
  sudo apt-get update && sudo apt-get install -y "${missing[@]}"
fi

say "3/5 Android build tools from Google (about 1 GB the first time)"
export ANDROID_HOME=${MGS2_ANDROID_HOME:-$work/android-sdk}
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/29.0.14206865
if [ ! -f "$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" ] ||
   [ ! -x "$ANDROID_HOME/build-tools/35.0.0/aapt2" ] || [ ! -f "$ANDROID_HOME/platforms/android-33/android.jar" ]; then
  if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
    curl -fL --retry 3 -o "$work/tools.zip" \
      https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
    rm -rf "$work/unpacked"; unzip -q "$work/tools.zip" -d "$work/unpacked"
    mkdir -p "$ANDROID_HOME/cmdline-tools"; rm -rf "$ANDROID_HOME/cmdline-tools/latest"
    mv "$work/unpacked/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"; rm -rf "$work/tools.zip" "$work/unpacked"
  fi
  echo "Google asks you to accept its license. Type y and press Enter."
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$ANDROID_HOME" \
    "ndk;29.0.14206865" "build-tools;35.0.0" "platforms;android-33"
fi

say "4/5 Recompiling and building (from 10 minutes to an hour)"
mkdir -p "$work/src/input"
rm -rf "$work/src/sdk" "$work/src/common" "$work/src/mgs2/src" "$work/src/mgs2/android"
cp -r "$kit/sdk" "$kit/common" "$kit/mgs2" "$work/src/"
chmod +x "$work/src/sdk/host/bin/"*
cmp -s "$work/programs/mgs-hd-programs/mgs2.xex" "$work/src/input/mgs2.xex" ||
  cp "$work/programs/mgs-hd-programs/mgs2.xex" "$work/src/input/mgs2.xex"
# Each compiler takes up to 1.5 GB.
memory=$(awk '/MemAvailable/ {print int($2 / 1572864)}' /proc/meminfo)
jobs=$(nproc); [ "$memory" -ge "$jobs" ] || jobs=$(( memory > 1 ? memory : 1 ))
echo "$jobs at a time"
cd "$work/src/mgs2"
if [ ! -f generated/mgs2/codegen.stamp ]; then
  (cd "$work/src/mgs2" && "$work/src/sdk/host/bin/rexglue" codegen mgs2_manifest.toml) >"$work/recompile.log" 2>&1 ||
    { tail -30 "$work/recompile.log"; die "the recompiler failed. The whole log is $work/recompile.log"; }
fi
cmake -S . -B out -G "Ninja Multi-Config" -DCMAKE_CONFIGURATION_TYPES=Release \
  -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-33 -DANDROID_STL=c++_shared \
  -Drexglue_DIR="$work/src/sdk/lib/cmake/rexglue" >"$work/configure.log" 2>&1 ||
  { tail -30 "$work/configure.log"; die "the setup failed. The whole log is $work/configure.log"; }
cmake --build out --config Release --target mgs2_android -j "$jobs" 2>&1 | tee "$work/build.log" ||
  die "the build failed. The whole log is $work/build.log"

say "5/5 Done"
version=$(sed -n 's/.* VERSION \([0-9.]*\) VERSION_CODE.*/\1/p' CMakeLists.txt)
cp out/mgs2_android/Release/mgs2_android.apk "$kit/MGS2-HD-Recomp-v$version.apk"
cat <<EOF
Your APK:  $kit/MGS2-HD-Recomp-v$version.apk
Copy it and your disc image to your Android device, install it and choose the disc in the app.

Keep the APK to yourself: it contains the game's code from your own disc.
Keep the file ~/.android/debug.keystore too, or later versions will not install over this one.
EOF
