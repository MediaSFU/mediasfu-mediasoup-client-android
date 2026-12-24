# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.11] - 2026-12-24

### Fixed

- Calls on one transport from several threads no longer abort the process
  ([#12](https://github.com/MediaSFU/mediasfu-mediasoup-client-android/issues/12)). Negotiations of one
  transport now run one at a time, and a failed negotiation inside `close()` is logged instead of ending
  the app.
- An exception thrown by `onConnect`, `onProduce`, `onProduceData` or `onTransportClose` now reaches the
  caller of `produce()`, `consume()` or `close()` instead of aborting the process.
- `dispose()` while another thread is still inside a call on the same transport no longer frees memory
  that call is using.

### Changed

- Methods of a disposed transport throw `IllegalStateException` instead of crashing.

## [1.0.10] - 2026-11-17

### Fixed

- Release RTP transceivers before shutting down the WebRTC signaling thread to prevent native crashes during transport disposal ([#11](https://github.com/MediaSFU/mediasfu-mediasoup-client-android/issues/11)).
- Compile the WebRTC stats patch with the bundled archive’s release settings in debug builds to prevent a separate teardown crash.

## [1.0.9] - 2026-11-17

### Fixed

- `Transport.updateIceServers()` now accepts RTCIceServer objects (`{ urls, username, credential }`, with `urls` as a
  string or an array) as well as plain URI strings, so TURN servers that need credentials can be applied to a live
  transport before `restartIce()`. Malformed entries raise a descriptive `MediasoupException`.

## [1.0.8] - 2026-09-04

### Fixed

- Validate caller-provided `PeerConnectionFactory` handles before native use.
- Reject malformed SDP generated during external-factory capability discovery with descriptive
  `MediasoupException` errors instead of opaque JSON failures.

### Added

- Document the WebRTC ABI and lifetime requirements for caller-provided factories.
- Cover `Device.load()` with an externally supplied factory in Android instrumentation tests.

## [1.0.0] - 2025-12-17

### 🎉 Initial Release (MediaSFU Fork)

This is the first release of MediaSFU's maintained fork of mediasoup-client-android.

### Added

- **WebRTC M137 Support** - Complete migration from M114 to M137
  - Full JNI layer rewrite (23 files) for move-only semantics compatibility
  - Updated `ScopedJavaGlobalRef` patterns throughout
  - New `AddTransceiver` signature support
  - M137 header reorganization

- **Extended Codec Support** via custom WebRTC build:
  - **H.264** - Hardware-accelerated video encoding/decoding
  - **PCMU** - G.711 μ-law audio codec
  - **PCMA** - G.711 A-law audio codec

- **Security Updates** - Latest patches from WebRTC M137

### Changed

- Updated NDK to 26.1.10909125
- Updated build target to Android SDK 31
- Removed insecure protocol workarounds from build.gradle

### Technical Details

Files modified for M137 migration:
- `scoped_java_ref.h` - Foundation header
- `jni_onload.cpp` - JNI initialization
- `jni_generator_helper.cpp` - Helper utilities
- `transport_jni.cpp` - Dual listener pattern (most complex)
- `peerconnection_jni.cpp` - AddTransceiver fix
- `device_jni.cpp`, `producer_jni.cpp`, `consumer_jni.cpp`
- `data_producer_jni.cpp`, `data_consumer_jni.cpp`
- And all corresponding header files

### Credits

This fork is based on [haiyangwu/mediasoup-client-android](https://github.com/haiyangwu/mediasoup-client-android) v3.4.0.
