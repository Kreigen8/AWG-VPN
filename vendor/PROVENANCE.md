# Bundled AmneziaWG engine

The Android tunnel Java source is copied from the official repository:
https://github.com/amnezia-vpn/amneziawg-android/tree/v3.1.20260814

- Tag: `v3.1.20260814`
- Commit: `5c16489e2cd9ed3a0a7a27c7445bba5238132f86`
- Source archive: https://codeload.github.com/amnezia-vpn/amneziawg-android/zip/refs/tags/v3.1.20260814
- Source archive SHA-256: `f0b3d8c1bd11df22451ba78db5f786474ec82c541beb0cd77cdf71c3cd4bd88b`
- License: Apache-2.0; original copyright headers preserved, full text in `AMNEZIAWG-LICENSE.txt`.
- `tunnel/routevpn.gradle` is the local build integration. The original `tunnel/build.gradle.kts` and native build files are retained for reference and are not executed by the root build.
- Two stale upstream test fixtures were corrected without changing production engine behavior: the invalid-integer test now uses `ListenPort = 0L` because v3 accepts persistent keepalive strings; the syntax-error test now omits `=` because an empty endpoint correctly produces an invalid-value error.
- Local production lifecycle patch: `GoBackend.VpnService.onDestroy()` calls `owner.stopStatusJob()` before tunnel cleanup so Android VPN revocation also stops the handshake polling thread.

The native bridge is built from `tunnel/tools/libwg-go/` by `scripts/build-engine.sh` on Linux with the Android NDK. [Build 51062028285](https://github.com/Kreigen8/AWG-VPN/actions/runs/51062028285) used commit `9ad5feb7b5acaa03e4872886abca707f11f9208c`. The Makefile and Go module files follow [upstream Android](https://github.com/amnezia-vpn/amneziawg-android/tree/2323d14f1ce3d6bca9129e22d93701636b0250d6/tunnel/tools/libwg-go). Go 1.25.0 is checksum-pinned and patched to use CLOCK_BOOTTIME, with automatic toolchain switching disabled. A local mutex serializes JNI access to the tunnel handle map during polling and shutdown. The Android package path is ru.routevpn.app.

| ABI | libwg-go.so SHA-256 |
| --- | --- |
| arm64-v8a | `5070fc8493fea61891a572ad195798369a13b54e0218ec8136edb19e642b5754` |
| armeabi-v7a | `2cd7ef4f52b0e03b9e7352ab955af65f9c3cf71f0b30ebf54e4a81c66ddfba01` |
| x86 | `2618b3dc9dce89bc00159214a270982a0cd843e0e6e04e053187f70421d4de8e` |
| x86_64 | `0a8f36409d2404e141e466b0a1bd2f1895b5ae7fe98e8f69c7e303341fd7b26a` |

The JNI bridge retains the original `org.amnezia.awg.GoBackend` Java package and method names, required by these native files. Only the userspace VPN engine is packaged; root-only command line executables are not bundled or used.

The upstream native `go.mod` pins `github.com/amnezia-vpn/amneziawg-go/v3` to `v3.1.20261221`, `golang.org/x/sys` to `v0.36.0`, `golang.org/x/crypto` to `v0.42.0`, and `golang.org/x/net` to `v0.44.0`. Upstream Go sources are MIT licensed; Go and the included x libraries use BSD-style licenses. Corresponding notices are in `licenses/`. Windows-only wintun is not linked into Android binaries.
