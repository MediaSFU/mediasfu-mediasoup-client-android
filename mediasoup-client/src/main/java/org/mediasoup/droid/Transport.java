package org.mediasoup.droid;

import org.webrtc.CalledByNative;
import org.webrtc.CalledByNativeUnchecked;

/**
 * A Transport instance in <b>libmediasoupclient</b> represents the local side of a <a
 * href="https://mediasoup.org/documentation/v3/mediasoup/api/#WebRtcTransport">WebRtcTransport</a>
 * in mediasoup server. A WebRTC transport connects a mediasoupclient {@link Device} with a
 * mediasoup <a href="https://mediasoup.org/documentation/v3/mediasoup/api/#Router">Router</a> at
 * media level and enables the sending of media (by means of {@link Producer} instances) or the
 * receiving of media (by means of {@link Consumer} instances).
 *
 * <p>Internally, the transport holds a WebRTC <a
 * href="https://w3c.github.io/webrtc-pc/#dom-rtcpeerconnection">PTCPeerConnection</a> instance.
 */
public abstract class Transport {

  private final Object mUseLock = new Object();
  private int mUsers = 0;
  private boolean mDisposed = false;

  /**
   * Marks the native transport as in use, so that {@link #dispose()} in another thread frees it only
   * after {@link #leave()}.
   *
   * @return false if the native transport is gone.
   */
  final boolean enter() {
    synchronized (mUseLock) {
      if (mDisposed && mUsers == 0) {
        return false;
      }
      mUsers++;
      return true;
    }
  }

  final void enterOrThrow() {
    if (!enter()) {
      throw new IllegalStateException(getClass().getSimpleName() + " has been disposed.");
    }
  }

  final void leave() {
    boolean free;
    synchronized (mUseLock) {
      mUsers--;
      free = mDisposed && mUsers == 0;
    }
    if (free) {
      freeNativeTransport();
    }
  }

  abstract void freeNativeTransport();

  /**
   * Releases the native memory. A transport that is still open is closed first, without calling
   * onTransportClose; call {@link #close()} before if you want those. When another thread is still
   * inside a call on this transport, the memory is released as soon as that call returns. No method
   * of this transport can be used afterwards.
   */
  public void dispose() {
    enterOrThrow();
    try {
      synchronized (mUseLock) {
        if (mDisposed) {
          throw new IllegalStateException(getClass().getSimpleName() + " has been disposed.");
        }
        mDisposed = true;
      }
      nativeDiscard();
    } finally {
      leave();
    }
  }

  /**
   * Transport identifier. It matches the <b>id</b> of the server side transport.
   *
   * @return const std::string&
   */
  public String getId() {
    enterOrThrow();
    try {
      return nativeGetId();
    } finally {
      leave();
    }
  }

  /**
   * The current connection state of the local peerconnection.
   *
   * @return const std::string& <a
   *     href="https://w3c.github.io/webrtc-pc/#rtcpeerconnectionstate-enum">RTCPeerConnectionState</a>
   */
  public String getConnectionState() {
    enterOrThrow();
    try {
      return nativeGetConnectionState();
    } finally {
      leave();
    }
  }

  /**
   * Custom data Object provided by the application in the transport constructor. The app can modify
   * its content at any time.
   *
   * @return const nlohmann::json&
   */
  public String getAppData() {
    enterOrThrow();
    try {
      return nativeGetAppData();
    } finally {
      leave();
    }
  }

  /**
   * Gets the local transport statistics by calling <b>getStats()</b>in the underlying
   * <b>RTCPeerConnection</b> instance.
   *
   * @return nlohmann::json& <a
   *     href="https://w3c.github.io/webrtc-pc/#dom-rtcstatsreport">RTCStatsReport</a>
   * @throws MediasoupException
   */
  public String getStats() throws MediasoupException {
    enterOrThrow();
    try {
      return nativeGetStats();
    } finally {
      leave();
    }
  }

  /**
   * Whether the transport is closed.
   *
   * @return bool
   */
  public boolean isClosed() {
    enterOrThrow();
    try {
      return nativeIsClosed();
    } finally {
      leave();
    }
  }

  /**
   * Instructs the underlying peerconnection to restart ICE by providing it with new remote ICE
   * parameters.
   *
   * @param iceParameters New ICE parameters of the server side transport.
   * @throws MediasoupException
   */
  public void restartIce(String iceParameters) throws MediasoupException {
    enterOrThrow();
    try {
      nativeRestartIce(iceParameters);
    } finally {
      leave();
    }
  }

  /**
   * Provides the underlying peerconnection with a new list of TURN servers.
   *
   * @param iceServers List of TURN servers to provide the local peerconnection with.
   * @throws MediasoupException
   */
  public void updateIceServers(String iceServers) throws MediasoupException {
    enterOrThrow();
    try {
      nativeUpdateIceServers(iceServers);
    } finally {
      leave();
    }
  }

  /** Closes the transport, including all its producers and consumers. */
  public void close() {
    enterOrThrow();
    try {
      nativeClose();
    } finally {
      leave();
    }
  }

  @CalledByNative
  public abstract long getNativeTransport();

  public interface Listener {

    /**
     * Called when the transport is about to establish the ICE+DTLS connection and needs to exchange
     * information with the associated server side transport.
     *
     * @param transport Transport instance.
     * @param dtlsParameters Local DTLS parameters.
     */
    @CalledByNativeUnchecked("Listener")
    void onConnect(Transport transport, String dtlsParameters);

    /**
     * Emitted when the local transport connection state changes.
     *
     * @param transport Transport instance.
     * @param connectionState Transport connection state.
     */
    @CalledByNative("Listener")
    void onConnectionStateChange(Transport transport, String connectionState);
  }

  private native String nativeGetId();

  private native String nativeGetConnectionState();

  private native String nativeGetAppData();

  // may throws MediasoupException;
  private native String nativeGetStats();

  private native boolean nativeIsClosed();

  // may throws MediasoupException;
  private native void nativeRestartIce(String iceParameters);

  // may throws MediasoupException;
  private native void nativeUpdateIceServers(String iceServers);

  private native void nativeClose();

  private native void nativeDiscard();
}
