package org.mediasoup.droid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mediasoup.droid.data.Parameters;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Calls into one transport from several threads, and listeners that throw. Every failure must reach
 * the caller as a Java exception; none may abort the process (issue #12).
 */
@RunWith(AndroidJUnit4.class)
public class ConcurrentCallsTest extends BaseTest {

  private static final int ROUNDS = 25;
  private static final int CONSUMERS = 4;

  private Device mDevice;
  private String mId;
  private String mIceParameters;
  private String mIceCandidates;
  private String mDtlsParameters;

  private interface Call {
    void run() throws Exception;
  }

  @Before
  @Override
  public void setUp() {
    super.setUp();
    try {
      JSONObject remote = new JSONObject(Parameters.nativeGenTransportRemoteParameters());
      mId = remote.getString("id");
      mIceParameters = remote.getString("iceParameters");
      mIceCandidates = remote.getString("iceCandidates");
      mDtlsParameters = remote.getString("dtlsParameters");
      mDevice = new Device();
      mDevice.load(Parameters.nativeGenRouterRtpCapabilities(), null);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  @After
  public void tearDown() {
    mDevice.dispose();
  }

  private SendTransport sendTransport(SendTransport.Listener listener) throws MediasoupException {
    return mDevice.createSendTransport(
        listener, mId, mIceParameters, mIceCandidates, mDtlsParameters);
  }

  private RecvTransport recvTransport(RecvTransport.Listener listener) throws MediasoupException {
    return mDevice.createRecvTransport(
        listener, mId, mIceParameters, mIceCandidates, mDtlsParameters);
  }

  private static Consumer consumeAudio(RecvTransport transport, Consumer.Listener listener)
      throws Exception {
    JSONObject remote = new JSONObject(Parameters.nativeGenConsumerRemoteParameters("audio/opus"));
    return transport.consume(
        listener,
        UUID.randomUUID().toString(),
        remote.getString("producerId"),
        remote.getString("kind"),
        remote.getString("rtpParameters"),
        null);
  }

  private Producer produceAudio(SendTransport transport, Producer.Listener listener)
      throws MediasoupException {
    return transport.produce(
        listener,
        PeerConnectionUtils.createAudioTrack(mContext, UUID.randomUUID().toString()),
        null,
        null,
        null);
  }

  /** Starts all calls at the same moment and returns what they threw. */
  private static List<Throwable> together(List<Call> calls) throws InterruptedException {
    CountDownLatch ready = new CountDownLatch(calls.size());
    CountDownLatch go = new CountDownLatch(1);
    CountDownLatch done = new CountDownLatch(calls.size());
    List<Throwable> thrown = new ArrayList<>();
    for (Call call : calls) {
      new Thread(
              () -> {
                ready.countDown();
                try {
                  go.await();
                  call.run();
                } catch (Throwable t) {
                  synchronized (thrown) {
                    thrown.add(t);
                  }
                } finally {
                  done.countDown();
                }
              },
              "lib-caller")
          .start();
    }
    ready.await();
    go.countDown();
    assertTrue("a call never returned", done.await(30, TimeUnit.SECONDS));
    return thrown;
  }

  @Test
  public void consumersClosedAtTheSameTime() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      RecvTransport transport =
          recvTransport(new FakeTransportListener.FakeRecvTransportListener());
      List<Call> calls = new ArrayList<>();
      for (int i = 0; i < CONSUMERS; i++) {
        Consumer consumer =
            consumeAudio(transport, new FakeTransportListener.FakeConsumerListener());
        calls.add(consumer::close);
      }
      assertEquals(new ArrayList<>(), together(calls));
      // The transport must still work afterwards.
      assertFalse(
          consumeAudio(transport, new FakeTransportListener.FakeConsumerListener()).isClosed());
      transport.close();
      transport.dispose();
    }
  }

  @Test
  public void producersClosedAtTheSameTime() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      SendTransport transport =
          sendTransport(new FakeTransportListener.FakeSendTransportListener());
      List<Call> calls = new ArrayList<>();
      for (int i = 0; i < 3; i++) {
        Producer producer =
            produceAudio(transport, new FakeTransportListener.FakeProducerListener());
        calls.add(producer::close);
      }
      assertEquals(new ArrayList<>(), together(calls));
      assertFalse(
          produceAudio(transport, new FakeTransportListener.FakeProducerListener()).isClosed());
      transport.close();
      transport.dispose();
    }
  }

  @Test
  public void closeWhileOthersConsume() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      RecvTransport transport =
          recvTransport(new FakeTransportListener.FakeRecvTransportListener());
      Consumer first = consumeAudio(transport, new FakeTransportListener.FakeConsumerListener());
      Consumer second = consumeAudio(transport, new FakeTransportListener.FakeConsumerListener());
      List<Call> calls = new ArrayList<>();
      calls.add(first::close);
      calls.add(second::close);
      calls.add(() -> consumeAudio(transport, new FakeTransportListener.FakeConsumerListener()));
      calls.add(() -> consumeAudio(transport, new FakeTransportListener.FakeConsumerListener()));
      assertEquals(new ArrayList<>(), together(calls));
      transport.close();
      transport.dispose();
    }
  }

  @Test
  public void transportLeftWhileOthersStillCall() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      RecvTransport transport =
          recvTransport(new FakeTransportListener.FakeRecvTransportListener());
      Consumer first = consumeAudio(transport, new FakeTransportListener.FakeConsumerListener());
      List<Call> calls = new ArrayList<>();
      calls.add(first::close);
      calls.add(() -> consumeAudio(transport, new FakeTransportListener.FakeConsumerListener()));
      calls.add(transport::getStats);
      calls.add(
          () -> {
            transport.close();
            transport.dispose();
          });
      for (Throwable t : together(calls)) {
        // Losing the race is fine, but only as an ordinary Java exception.
        assertTrue(
            String.valueOf(t),
            t instanceof MediasoupException || t instanceof IllegalStateException);
      }
    }
  }

  @Test
  public void exceptionInOnProduceReachesTheCaller() throws Exception {
    RuntimeException left = new RuntimeException("user left");
    AtomicInteger asked = new AtomicInteger();
    SendTransport transport =
        sendTransport(
            new FakeTransportListener.FakeSendTransportListener() {
              @Override
              public String onProduce(Transport t, String kind, String rtp, String appData) {
                if (asked.incrementAndGet() == 1) {
                  throw left;
                }
                return super.onProduce(t, kind, rtp, appData);
              }
            });
    try {
      produceAudio(transport, new FakeTransportListener.FakeProducerListener());
      fail("produce() must throw what the listener threw");
    } catch (RuntimeException e) {
      assertSame(left, e);
    }
    assertNotNull(
        produceAudio(transport, new FakeTransportListener.FakeProducerListener()).getId());
    transport.close();
    transport.dispose();
  }

  /**
   * What the MediaSFU Kotlin SDK does when the server does not answer: wait 5 seconds, close the
   * transport and let the TimeoutException out. Kotlin has no checked exceptions, so it leaves
   * onProduce as it is.
   */
  @Test
  public void timeoutInOnProduceReachesTheCaller() throws Exception {
    SendTransport transport =
        sendTransport(
            new FakeTransportListener.FakeSendTransportListener() {
              @Override
              public String onProduce(Transport t, String kind, String rtp, String appData) {
                try {
                  return new CompletableFuture<String>().get(5, TimeUnit.SECONDS);
                } catch (Exception e) {
                  t.close();
                  throw ConcurrentCallsTest.<RuntimeException>unchecked(e);
                }
              }
            });
    try {
      produceAudio(transport, new FakeTransportListener.FakeProducerListener());
      fail("produce() must throw the timeout");
    } catch (Exception e) {
      assertTrue(String.valueOf(e), e instanceof TimeoutException);
    }
    assertTrue(transport.isClosed());
    transport.dispose();
  }

  @SuppressWarnings("unchecked")
  private static <T extends Throwable> RuntimeException unchecked(Throwable t) throws T {
    throw (T) t;
  }

  @Test
  public void exceptionInOnConnectReachesTheCaller() throws Exception {
    RuntimeException noAnswer = new RuntimeException("no answer from the server");
    RecvTransport transport =
        recvTransport(
            new FakeTransportListener.FakeRecvTransportListener() {
              @Override
              public void onConnect(Transport t, String dtlsParameters) {
                throw noAnswer;
              }
            });
    try {
      consumeAudio(transport, new FakeTransportListener.FakeConsumerListener());
      fail("consume() must throw what the listener threw");
    } catch (RuntimeException e) {
      assertSame(noAnswer, e);
    }
    transport.close();
    transport.dispose();
  }

  @Test
  public void exceptionInOnTransportCloseReachesTheCaller() throws Exception {
    RuntimeException broken = new RuntimeException("screen is gone");
    AtomicInteger told = new AtomicInteger();
    RecvTransport transport =
        recvTransport(new FakeTransportListener.FakeRecvTransportListener());
    for (int i = 0; i < 2; i++) {
      consumeAudio(
          transport,
          consumer -> {
            told.incrementAndGet();
            throw broken;
          });
    }
    try {
      transport.close();
      fail("close() must throw what the listener threw");
    } catch (RuntimeException e) {
      assertSame(broken, e);
    }
    assertTrue(transport.isClosed());
    assertEquals("every consumer hears about it", 2, told.get());
    transport.dispose();
  }

  @Test
  public void disposeAloneDoesNotCallOnTransportClose() throws Exception {
    FakeTransportListener.FakeConsumerListener listener =
        new FakeTransportListener.FakeConsumerListener();
    RecvTransport transport =
        recvTransport(new FakeTransportListener.FakeRecvTransportListener());
    Consumer consumer = consumeAudio(transport, listener);
    transport.dispose();
    assertEquals(0, listener.mOnTransportCloseTimesCalled);
    assertTrue(consumer.isClosed());
    // Must not reach for the transport that is gone.
    consumer.close();
  }

  @Test
  public void leavingDoesNotWaitForAnUnansweredProduce() throws Exception {
    CountDownLatch asked = new CountDownLatch(1);
    CountDownLatch answer = new CountDownLatch(1);
    SendTransport transport =
        sendTransport(
            new FakeTransportListener.FakeSendTransportListener() {
              @Override
              public String onProduce(Transport t, String kind, String rtp, String appData) {
                asked.countDown();
                try {
                  answer.await(20, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                  throw new IllegalStateException(e);
                }
                return super.onProduce(t, kind, rtp, appData);
              }
            });
    AtomicReference<Throwable> thrown = new AtomicReference<>();
    Thread producing =
        new Thread(
            () -> {
              try {
                produceAudio(transport, new FakeTransportListener.FakeProducerListener());
              } catch (Throwable t) {
                thrown.set(t);
              }
            });
    producing.start();
    assertTrue(asked.await(10, TimeUnit.SECONDS));

    long start = System.nanoTime();
    transport.close();
    transport.dispose();
    assertTrue(
        "leaving must not wait for the server",
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 3000);

    answer.countDown();
    producing.join(10000);
    assertFalse(producing.isAlive());
    assertTrue(String.valueOf(thrown.get()), thrown.get() instanceof MediasoupException);
  }
}
