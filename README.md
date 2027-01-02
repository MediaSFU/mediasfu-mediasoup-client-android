<p align="center">
  <img src="https://www.mediasfu.com/logo192.png" width="100" alt="MediaSFU Logo">
</p>

<p align="center">
  <a href="https://central.sonatype.com/search?q=g:com.mediasfu+mediasoup-client"><img src="https://img.shields.io/maven-central/v/com.mediasfu/mediasoup-client.svg?label=Maven%20Central" alt="Maven Central"></a>
  <a href="https://opensource.org/licenses/MIT"><img src="https://img.shields.io/badge/License-MIT-yellow.svg" alt="License: MIT"></a>
  <a href="https://twitter.com/media_sfu"><img src="https://img.shields.io/badge/Twitter-1DA1F2?style=flat&logo=twitter&logoColor=white" alt="Twitter"></a>
  <a href="https://github.com/MediaSFU"><img src="https://img.shields.io/badge/GitHub-181717?style=flat&logo=github&logoColor=white" alt="GitHub"></a>
  <a href="https://www.mediasfu.com/"><img src="https://img.shields.io/badge/Website-4285F4?style=flat&logo=google-chrome&logoColor=white" alt="Website"></a>
  <a href="https://www.youtube.com/channel/UCELghZRPKMgjih5qrmXLtqw"><img src="https://img.shields.io/badge/YouTube-FF0000?style=flat&logo=youtube&logoColor=white" alt="YouTube"></a>
  <a href="https://www.mediasfu.com/forums"><img src="https://img.shields.io/badge/Community-Forum-blue?style=flat&logo=discourse&logoColor=white" alt="Community"></a>
</p>

<p align="center">
  <a href="https://mediasfu.com"><img src="https://img.shields.io/badge/Built%20with-MediaSFU-blue" alt="Built with MediaSFU"></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-3DDC84?style=flat&logo=android&logoColor=white" alt="Android"></a>
  <a href="https://mediasoup.org"><img src="https://img.shields.io/badge/mediasoup-v3-orange" alt="mediasoup v3"></a>
</p>

---

# mediasfu-mediasoup-client-android

**MediaSFU's maintained fork** of [haiyangwu/mediasoup-client-android](https://github.com/haiyangwu/mediasoup-client-android), with H.264, PCMU and PCMA compiled in.

## 🎞️ Codecs

- **Video:** H.264, VP8, VP9
- **Audio:** Opus, PCMU (G.711 μ-law), PCMA (G.711 A-law)

---

## 📦 Installation

### Gradle (Maven Central)

<!-- MEDIASOUP_CLIENT_INSTALLATION:START -->
```groovy
dependencies {
    implementation 'com.mediasfu:mediasoup-client:1.0.11'
}
```
<!-- MEDIASOUP_CLIENT_INSTALLATION:END -->

The dependency version above is sourced from `version.properties`. Maintainers can update it with `./gradlew syncReadmeVersion`; Maven Central publication verifies that this snippet is current.

### Manual AAR

Download `mediasoup-client-<version>.aar` from [Maven Central](https://repo1.maven.org/maven2/com/mediasfu/mediasoup-client/):

```groovy
dependencies {
    implementation files('libs/mediasoup-client-<version>.aar')
}
```

---

## 📖 Quick Start

### 1. Initialize MediasoupClient

```java
import org.mediasoup.droid.MediasoupClient;

MediasoupClient.initialize(getApplicationContext());
```

### 2. Create Device and Load Capabilities

```java
import org.mediasoup.droid.Device;

Device device = new Device();
String routerRtpCapabilities = // ... from your server
device.load(routerRtpCapabilities, null);
```

To reuse an application-owned WebRTC factory, pass it consistently to `Device.load()` and transport
creation:

```java
PeerConnection.Options options = new PeerConnection.Options();
options.setFactory(peerConnectionFactory);
device.load(routerRtpCapabilities, options);
```

The factory must be created from the `org.webrtc` classes supplied transitively by this library and
must remain alive until all devices and transports using it are disposed. Mixing another WebRTC AAR
or disposing the factory early is not ABI-safe. Version 1.0.8 validates disposed factories and
malformed capability offers with Java exceptions rather than allowing opaque native failures.

### 3. Produce Media

```java
import org.mediasoup.droid.SendTransport;
import org.mediasoup.droid.Producer;

SendTransport sendTransport = device.createSendTransport(
    listener, transportId, iceParameters, iceCandidates, dtlsParameters
);

Producer videoProducer = sendTransport.produce(
    producerListener, videoTrack, encodings, codecOptions, codec
);
```

### 4. Consume Media

```java
import org.mediasoup.droid.RecvTransport;
import org.mediasoup.droid.Consumer;

RecvTransport recvTransport = device.createRecvTransport(
    listener, transportId, iceParameters, iceCandidates, dtlsParameters
);

Consumer consumer = recvTransport.consume(
    consumerListener, consumerId, producerId, kind, rtpParameters, appData
);
```

### 5. Threads and Leaving

- Transports, producers and consumers can be called from any thread. Calls that negotiate on the same
  transport run one after the other; `close()` never waits for them.
- `onConnect`, `onProduce`, `onProduceData` and `onTransportClose` run on the thread that made the
  call. What they throw comes out of that call, for example out of `produce()`.
- Do not call `produce()` or `consume()` on a transport from inside its own `onConnect`, and do not
  answer `onConnect` from a thread that is itself waiting in one of these calls.
- When leaving, call `transport.close()` and then `transport.dispose()` once. Both are safe while
  another thread is still inside a call on the transport. `dispose()` alone closes it too, but does not
  call `onTransportClose`.

---

## 📱 Supported ABIs

| Architecture | Supported | Notes |
|-------------|-----------|-------|
| `arm64-v8a` | ✅ | Primary target (modern devices) |
| `armeabi-v7a` | ✅ | Legacy 32-bit ARM |
| `x86_64` | ✅ | Emulator support |
| `x86` | ✅ | Legacy emulator |

---

## 🔨 Build from Source

### Prerequisites

- NDK 26.1.10909125
- CMake 3.22+

### Build Steps

The prebuilt `libwebrtc.a` files are stored with Git LFS, and downloading them from this repository
does not work at the moment. The original project has the same files with the same checksums, so clone
without them and fetch them from there (about 500 MB):

```bash
GIT_LFS_SKIP_SMUDGE=1 git clone https://github.com/MediaSFU/mediasfu-mediasoup-client-android.git
cd mediasfu-mediasoup-client-android

for abi in arm64-v8a armeabi-v7a x86 x86_64; do
  file=mediasoup-client/deps/webrtc/lib/$abi/libwebrtc.a
  curl -fL -o $file https://media.githubusercontent.com/media/haiyangwu/mediasoup-client-android/dc3d812974991d9b94efbc303aa2deb358928546/$file
done

cp gradle.properties.template gradle.properties
sh gradlew :mediasoup-client:assembleRelease
```

---

## 🛠️ Technical Details

### Dependencies

| Dependency | Version | Notes |
|------------|---------|-------|
| WebRTC | Prebuilt static library | With H.264, PCMU and PCMA |
| libmediasoupclient | 3.x | C++ mediasoup client library |
| AndroidX AppCompat | 1.6.1 | Compatibility library |

---

## 🙏 Credits & Acknowledgments

This project is a fork of the excellent work by:

- **[haiyangwu](https://github.com/haiyangwu)** - Original [mediasoup-client-android](https://github.com/haiyangwu/mediasoup-client-android) author
- **[versatica](https://github.com/versatica)** - [mediasoup](https://mediasoup.org) and [libmediasoupclient](https://github.com/versatica/libmediasoupclient) team
- **WebRTC Project** - [webrtc.org](https://webrtc.org)

---

**More from MediaSFU:** [SDKs with finished video rooms](https://mediasfu.com/docs/sdks/) · [Sign language](https://mediasfu.com/sign-language) (an avatar signs what people say) · [Meeting Assist](https://mediasfu.com/meeting-assist) (live translation, captions and AI notes in your Zoom, Teams or Google Meet calls)

## 📚 Related MediaSFU SDKs

<table>
  <tr>
    <td align="center"><a href="https://github.com/MediaSFU/MediaSFU-ReactNative"><img src="https://img.shields.io/badge/React_Native-20232A?style=for-the-badge&logo=react&logoColor=61DAFB" alt="React Native"></a></td>
    <td align="center"><a href="https://github.com/MediaSFU/MediaSFU-ReactNative-Expo"><img src="https://img.shields.io/badge/Expo-000020?style=for-the-badge&logo=expo&logoColor=white" alt="Expo"></a></td>
    <td align="center"><a href="https://github.com/MediaSFU/mediasfu-sdk-kotlin"><img src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin"></a></td>
  </tr>
  <tr>
    <td align="center"><a href="https://github.com/MediaSFU/MediaSFU-Angular"><img src="https://img.shields.io/badge/Angular-DD0031?style=for-the-badge&logo=angular&logoColor=white" alt="Angular"></a></td>
    <td align="center"><a href="https://github.com/MediaSFU/MediaSFUVue"><img src="https://img.shields.io/badge/Vue.js-35495E?style=for-the-badge&logo=vuedotjs&logoColor=4FC08D" alt="Vue.js"></a></td>
    <td align="center"><a href="https://github.com/MediaSFU/MediaSFU-ReactJS"><img src="https://img.shields.io/badge/React-20232A?style=for-the-badge&logo=react&logoColor=61DAFB" alt="ReactJS"></a></td>
  </tr>
</table>

---

## 📄 License

MIT License - See [LICENSE](LICENSE) for details.

---

<p align="center">
  <strong>Maintained by <a href="https://mediasfu.com">MediaSFU</a></strong>
  <br>
  Part of the MediaSFU SDK ecosystem
</p>

<p align="center">
  <a href="https://mediasfu.com"><img src="https://www.mediasfu.com/logo192.png" width="50" alt="MediaSFU"></a>
</p>
