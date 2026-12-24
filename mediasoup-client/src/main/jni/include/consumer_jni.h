#ifndef MEDIASOUP_CLIENT_ANDROID_CONSUMER_JNI_H
#define MEDIASOUP_CLIENT_ANDROID_CONSUMER_JNI_H

#include "common_jni.h"
#include <Consumer.hpp>
#include <jni.h>
#include <mutex>

namespace mediasoupclient
{
class ConsumerListenerJni final : public Consumer::Listener
{
public:
	ConsumerListenerJni(JNIEnv* env, const JavaRef<jobject>& j_listener);

	~ConsumerListenerJni()
	{
	}

	void OnTransportClose(Consumer* native_consumer) override;

public:
	void SetJConsumer(JNIEnv* env, const JavaRef<jobject>& j_consumer)
	{
		(void)env;
		const std::lock_guard<std::mutex> lock(mutex_);
		j_consumer_ = j_consumer;
	}

private:
	webrtc::ScopedJavaGlobalRef<jobject> j_listener_global_;
	// j_consumer_ is set after the native object exists, maybe while another thread closes the transport.
	std::mutex mutex_;
	webrtc::ScopedJavaGlobalRef<jobject> j_consumer_;
};

class OwnedConsumer
{
public:
	OwnedConsumer(Consumer* consumer, ConsumerListenerJni* listener)
	  : consumer_(consumer), listener_(listener)
	{
	}

	~OwnedConsumer()
	{
		delete listener_;
		delete consumer_;
	}

	Consumer* consumer() const
	{
		return consumer_;
	}

private:
	Consumer* consumer_;
	ConsumerListenerJni* listener_;
};

ScopedJavaLocalRef<jobject> NativeToJavaConsumer(
  JNIEnv* env, Consumer* consumer, ConsumerListenerJni* listener);

} // namespace mediasoupclient

#endif // MEDIASOUP_CLIENT_ANDROID_CONSUMER_JNI_H
