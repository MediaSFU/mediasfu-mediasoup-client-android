#ifndef MEDIASOUP_CLIENT_ANDROID_COMMON_JNI_H
#define MEDIASOUP_CLIENT_ANDROID_COMMON_JNI_H

#include "include/scoped_java_ref.h"
#include "MediaSoupClientErrors.hpp"
#include <json.hpp>
#include <memory>

#define MEDIASOUP_CLIENT_EXCEPTION "org/mediasoup/droid/MediasoupException"

#define THROW_JAVA_EXCEPTION(env, e, name)                                                         \
	jclass clazz = env->FindClass(name);                                                             \
	env->ThrowNew(clazz, e.what());                                                                  \
	env->DeleteLocalRef(clazz);

// What a listener threw goes back to the caller unchanged, everything else
// becomes a MediasoupException.
#define THROW_MEDIASOUP_CLIENT_EXCEPTION(env, e)                                                   \
	if (!mediasoupclient::RethrowListenerException(env, e))                                          \
	{                                                                                                \
		THROW_JAVA_EXCEPTION(env, e, MEDIASOUP_CLIENT_EXCEPTION)                                       \
	}

namespace mediasoupclient
{
using nlohmann::json;

// Carries an exception thrown by an application listener through the native
// code to the Java call that caused it.
class ListenerException final : public MediaSoupClientError
{
public:
	ListenerException(JNIEnv* env, jthrowable throwable)
	  : MediaSoupClientError("exception in an application listener"),
	    throwable_(std::make_shared<webrtc::ScopedJavaGlobalRef<jobject>>(
	      env, webrtc::JavaParamRef<jobject>(env, throwable)))
	{
	}

	void Rethrow(JNIEnv* env) const
	{
		env->Throw(static_cast<jthrowable>(throwable_->obj()));
	}

private:
	// Shared, because C++ exceptions must be copyable.
	std::shared_ptr<webrtc::ScopedJavaGlobalRef<jobject>> throwable_;
};

// To be called right after a listener ran.
inline void ThrowIfListenerThrew(JNIEnv* env)
{
	jthrowable throwable = env->ExceptionOccurred();

	if (throwable == nullptr)
		return;

	env->ExceptionClear();
	ListenerException exception(env, throwable);
	env->DeleteLocalRef(throwable);

	throw exception;
}

inline bool RethrowListenerException(JNIEnv* env, const std::exception& e)
{
	const auto* exception = dynamic_cast<const ListenerException*>(&e);

	if (exception == nullptr)
		return false;

	exception->Rethrow(env);

	return true;
}
} // namespace mediasoupclient

#endif // MEDIASOUP_CLIENT_ANDROID_COMMON_JNI_H
