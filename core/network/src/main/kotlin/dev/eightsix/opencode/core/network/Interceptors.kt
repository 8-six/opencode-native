package dev.eightsix.opencode.core.network

import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.Response

/** Adds `Authorization: Basic username:secret` when a secret exists (04 §1). */
class AuthInterceptor(
    private val username: () -> String,
    private val secret: () -> String?,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val secret = secret()
        val request =
            if (secret.isNullOrEmpty() || chain.request().header("Authorization") != null) {
                chain.request()
            } else {
                chain
                    .request()
                    .newBuilder()
                    .header("Authorization", Credentials.basic(username(), secret))
                    .build()
            }
        return chain.proceed(request)
    }
}

class UserAgentInterceptor(
    private val value: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(
            chain
                .request()
                .newBuilder()
                .header("User-Agent", value)
                .build(),
        )
}
