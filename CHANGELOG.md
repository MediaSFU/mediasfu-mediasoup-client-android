# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

**Correction (January 2027):** earlier versions of the README and this changelog named WebRTC M137.
Versions 1.0.0 to 1.0.11 contain WebRTC from August 2021 (M94).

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

- **Codecs** compiled in:
  - **H.264** - video codec
  - **PCMU** - G.711 μ-law audio codec
  - **PCMA** - G.711 A-law audio codec

### Changed

- Updated NDK to 26.1.10909125

### Credits

This fork is based on [haiyangwu/mediasoup-client-android](https://github.com/haiyangwu/mediasoup-client-android) v3.4.0.
