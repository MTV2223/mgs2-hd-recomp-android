#!/usr/bin/env python3
"""Collects what the app needs to build MGS2 on the device: kit/ with headers, link inputs and our objects."""
import os, re, shutil, subprocess, sys
from pathlib import Path
P = Path('/home/claude/mgs-hd-android/mgs2'); B = P / 'out/build/android-arm64'
SDK = Path('/home/claude/refs/rexglue-sdk/out/install/android-arm64')
NDK = Path('/home/claude/android/sdk/ndk/29.0.14206865/toolchains/llvm/prebuilt/linux-x86_64')
SYS = NDK / 'sysroot'; RES = Path(sys.argv[2]) if len(sys.argv) > 2 else next((NDK / 'lib/clang').iterdir())
K = Path(sys.argv[1]); shutil.rmtree(K, ignore_errors=True); K.mkdir(parents=True)
def run(*a): return subprocess.run(a, capture_output=True, text=True, check=True).stdout
deps = set(); keep = False
for line in run('ninja', '-C', str(B), '-f', 'build-Release.ninja', '-t', 'deps').split('\n'):
    if line and not line.startswith(' '): keep = 'mgs2_recompiled.dir' in line
    elif keep and line.strip(): deps.add(os.path.realpath(os.path.join(B, line.strip())))
def put(src, dst):
    dst.parent.mkdir(parents=True, exist_ok=True); shutil.copy2(src, dst)
n = 0; other = []
for d in sorted(deps):
    d = Path(d)
    for root, name in ((SYS / 'usr/include', 'sys'), (SDK / 'include', 'sdk')):
        if d.is_relative_to(root): put(d, K / 'include' / name / d.relative_to(root)); n += 1; break
    else:
        if not d.is_relative_to(P / 'generated') and not d.is_relative_to(B) and 'lib/clang' not in str(d): other.append(d)
print(n, 'headers; elsewhere:', other)
shutil.copytree(RES / 'include', K / 'clang/include', ignore=shutil.ignore_patterns('*cuda*', '*opencl*', 'hlsl*', '*openmp*', 'ppc_*', '*riscv*', '*wasm*', '*avx*', '*amx*', 'llvm_*', '*.modulemap', 'altivec.h', 'vecintrin.h', '*hexagon*', 'arm_sve.h', 'arm_sme.h', 'arm_mve.h'))
# our own objects and the static libraries of the link
link = [l for l in run('ninja', '-C', str(B), '-f', 'build-Release.ninja', '-t', 'commands', 'mgs2').split('\n') if '-o Release/libmgs2.so' in l][0].split()
order = []
for w in link[link.index('Release/libmgs2.so') + 1:]:
    if 'mgs2_recompiled.dir' in w: continue
    if w.endswith('.o') or w.endswith('.a'):
        src = Path(w) if w.startswith('/') else B / w
        put(src, K / 'lib' / src.name); order.append('lib/' + src.name)
        subprocess.run([str(NDK / 'bin/llvm-strip'), '-g', str(K / 'lib' / src.name)], check=True)
    elif w.endswith('.so'): order.append('SO:' + Path(w).name)
    elif w in ('&&', ':'): break
    elif w.startswith('-l'): order.append(w)
    else: print('skipped', w)
S = SYS / 'usr/lib/aarch64-linux-android'
rt = next((NDK / 'lib/clang').iterdir()) / 'lib/linux'
for f in ('crtbegin_so.o', 'crtend_so.o', 'libc.so', 'libm.so', 'libdl.so', 'liblog.so', 'libandroid.so'): put(S / '33' / f, K / 'lib/sys' / f)
put(rt / 'libclang_rt.builtins-aarch64-android.a', K / 'lib/sys/libbuiltins.a'); put(rt / 'aarch64/libunwind.a', K / 'lib/sys/libunwind.a')
for f in ('mgs2_manifest.toml',): put(P / f, K / 'project/mgs2' / f)
shutil.copytree(P / 'src', K / 'project/mgs2/src')
(K / 'link.txt').write_text('\n'.join(order) + '\n'); print(order)
