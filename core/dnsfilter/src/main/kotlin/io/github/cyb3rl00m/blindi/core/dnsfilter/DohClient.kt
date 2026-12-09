package io.github.cyb3rl00m.blindi.core.dnsfilter

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** DNS-over-HTTPS (RFC 8484) over HTTP/2. Some providers, such as Quad9, no longer accept HTTP/1.1. */
class DohClient(private val url: String, private val client: OkHttpClient = shared) {

    /** Returns the answer with the caller's message ID restored, or null on any failure. */
    fun resolve(query: ByteArray): ByteArray? = try {
        val request = Request.Builder()
            .url(url)
            .header("Accept", MEDIA_TYPE)
            .post(DnsPacket.withId(query, 0).toRequestBody(MEDIA))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null || body.contentLength() > MAX_ANSWER) {
                Log.w(TAG, "DoH HTTP ${response.code} ${response.protocol}")
                null
            } else {
                body.bytes().takeIf { it.size in 12..MAX_ANSWER }?.let { DnsPacket.withId(it, DnsPacket.id(query)) }
            }
        }
    } catch (e: IOException) {
        // Only the error type is logged, never the name looked up.
        Log.w(TAG, "DoH failed: ${e.javaClass.simpleName}: ${e.message}")
        null
    } catch (e: IllegalArgumentException) {
        Log.w(TAG, "DoH failed: ${e.message}")
        null
    }

    companion object {
        private const val TAG = "BlindiDns"
        private const val MEDIA_TYPE = "application/dns-message"
        private val MEDIA = MEDIA_TYPE.toMediaType()
        private const val MAX_ANSWER = 65_535

        val shared: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .callTimeout(8, TimeUnit.SECONDS)
                .build()
        }
    }
}
