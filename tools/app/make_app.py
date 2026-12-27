#!/usr/bin/env python3
"""Makes the public app: no game code, it builds the game on the device from the player's disc.

    python3 make_app.py <kit.zip> <zig for aarch64> <out.apk>
"""
import re, shutil, subprocess, sys, zipfile
from pathlib import Path
kit, zig, out = map(Path, sys.argv[1:4])
P = Path(__file__).resolve().parent.parent; M = P / 'mgs2'
SDK = Path('/home/claude/android/sdk'); BT = SDK / 'build-tools/35.0.0'
NDK = SDK / 'ndk/29.0.14206865/toolchains/llvm/prebuilt/linux-x86_64/bin'
REX = Path('/home/claude/refs/rexglue-sdk/out/android-arm64/Release/rexglue')
R = M / 'out/build/android-arm64/mgs2_android/Release'
W = Path('/tmp/make_app'); shutil.rmtree(W, ignore_errors=True); lib = W / 'x/lib/arm64-v8a'; lib.mkdir(parents=True)
def run(*a): subprocess.run([str(x) for x in a], check=True, stdout=subprocess.DEVNULL)
text = (M / 'CMakeLists.txt').read_text(); version = re.search(r'MGS2_VERSION ([\d.]+)', text)[1]; code = re.search(r'VERSION_CODE (\d+)', text)[1]
m = (M / 'android/AndroidManifest.xml.in').read_text()
for a, b in (('@apk_package@', 'io.github.mtv2223.mgs2recomp'), ('@MGS2_VERSION_CODE@', code), ('@MGS2_VERSION@', version), ('@apk_label@', 'MGS2 HD Recomp'), ('@apk_libraries@', 'libmgs2.so,libSDL3.so,librexbase.so'), ('android:debuggable="true"', 'android:debuggable="false"')):
    assert a in m, a; m = m.replace(a, b)
(W / 'AndroidManifest.xml').write_text(m)
run(BT / 'aapt2', 'compile', '--dir', M / 'android/res', '-o', W / 'res.zip')
shutil.copytree(M / 'android/assets', W / 'assets'); shutil.copy(kit, W / 'assets/kit.zip')
run(BT / 'aapt2', 'link', '-I', SDK / 'platforms/android-33/android.jar', '--manifest', W / 'AndroidManifest.xml', '-A', W / 'assets', '-0', 'zip', '--min-sdk-version', 33, '--target-sdk-version', 33, '-o', W / 'u.apk', W / 'res.zip')
with zipfile.ZipFile(R / 'mgs2_android.apk') as z:
    (W / 'x/classes.dex').write_bytes(z.read('classes.dex'))
    for n in z.namelist():
        if n.startswith('lib/') and not n.endswith('/libmgs2.so') and not n.endswith('xenos-null.so'): (lib / Path(n).name).write_bytes(z.read(n))
shutil.copy(REX, lib / 'librexglue.so'); shutil.copy(zig, lib / 'libzig.so')
for f in lib.iterdir():
    if f.name != 'libzig.so': run(NDK / 'llvm-strip', '--strip-unneeded', f)
subprocess.run(['zip', '-qr9', str(W / 'u.apk'), 'classes.dex', 'lib'], cwd=W / 'x', check=True)
run(BT / 'zipalign', '-f', '-p', '4', W / 'u.apk', W / 'a.apk')
run(BT / 'apksigner', 'sign', '--ks', P / 'signing/release.keystore', '--ks-pass', f"file:{P / 'signing/release-password.txt'}", '--ks-key-alias', 'mgs2', '--out', out, W / 'a.apk')
with zipfile.ZipFile(out) as z: assert not [n for n in z.namelist() if 'libmgs2' in n]
print(out, version, out.stat().st_size >> 20, 'MB')
