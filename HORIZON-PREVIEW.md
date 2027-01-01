# Horizon 26.4.1 preview for Cubiq

This branch builds an experimental Android ARM64 library. Keep 26.3 installed separately.
The preview uses the upstream native input path. The 26.3 JNI controls, audio, controllers
and the automatic 26.3 installer are outside this preview.

## Reproduce the native build

The workflow in .github/workflows/horizon-port.yml runs on changes under native/ on
port/horizon-26.4.1. It checks out [Horizon](https://github.com/horizon-rust/horizon/tree/03eb48c5ff19390eebe025892885fa6f82c3fedb)
and applies native/prepare.py. Android startup and the game thread reservation are adapted
from [Starling](https://github.com/starling-client/starling/tree/f1a187f08476fd77fd866b426e273d811cc119e7).
See their LGPL licenses and third-party notices before distributing a build.
The upstream engine, its pinned dependencies, and this branch together form the build source.

The experimental-26.4.1-arm64-v8a artifact contains libhorizon_android.so, its checksum and
the exported entry points. The native-probe artifact is a standalone, debug-only test APK
with a disposable signing key. Each run uses a new key. Do not put real saves in this app.
The Cubiq ARM64 debug workflow pins a tested run ID and checksum in build.yml and packages
the library as libhorizon_2641.so. Update both values together after testing a new build.
Expired artifacts require rebuilding and refreshing this pin. Release builds omit the preview library.

## Test with local files

Use horizon-prepare from this revision on the player's own 26.4.1 installation.
Verify the prepared output with its --check command. Keep game resources off GitHub.
For the probe, place that output inside the debuggable app at
files/.local/horizon-client/26.4.1/ using adb run-as com.cubiq.horizonprobe.
The Cubiq debug APK uses the same relative path inside its own private files.
The preview writes its settings and saves under files/app_data/26.4.1/.
Check startup, world creation, save and reload on an expendable test world.
Inspect files/app_data/26.4.1/logs/latest.log and Android logcat for worker panics.
