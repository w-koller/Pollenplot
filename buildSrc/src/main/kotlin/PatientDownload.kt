import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.time.Duration

/**
 * Fetches a file over HTTP, trying again when the server is busy or the connection fails. Hugging Face and Kaggle turn
 * a build away now and then with 429 (too many requests), and that says nothing about the build. An answer that would
 * be the same next time, such as 404, fails at once.
 */
class PatientDownload(
    private val waits: List<Duration> = listOf(5L, 15L, 45L, 90L).map(Duration::ofSeconds),
    private val timeout: Duration = Duration.ofSeconds(60),
    private val onRetry: (String) -> Unit = {},
    private val sleep: (Duration) -> Unit = { Thread.sleep(it.toMillis()) },
) {
    private class Refused(val code: Int, val retryAfter: Duration?, url: String) : IOException("The server answered $code for $url") {
        val passing: Boolean get() = code == 408 || code == 429 || code >= 500
    }

    /** Writes what [url] holds to [target], replacing what an attempt before left there. */
    fun fetch(url: String, target: File) {
        for (attempt in 0..waits.size) {
            try {
                return once(url, target)
            } catch (error: IOException) {
                val refused = error as? Refused
                if (attempt == waits.size || refused?.passing == false) throw error
                // The server's own Retry-After is followed when it asks for longer, up to a limit a build can wait.
                val wait = maxOf(waits[attempt], minOf(refused?.retryAfter ?: Duration.ZERO, LONGEST_WAIT))
                onRetry("${error.message ?: error}. Trying again in ${wait.toSeconds()} seconds.")
                sleep(wait)
            }
        }
    }

    private fun once(url: String, target: File) {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = timeout.toMillis().toInt()
        connection.readTimeout = timeout.toMillis().toInt()
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw Refused(code, connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()?.takeIf { it > 0 }?.let(Duration::ofSeconds), url)
            }
            connection.inputStream.use { input -> target.outputStream().use { input.copyTo(it) } }
            // Java ends a body that was cut short as if it were whole, so its size is checked against what was promised.
            val promised = connection.contentLengthLong
            if (promised >= 0 && target.length() != promised) throw IOException("Only ${target.length()} of $promised bytes came from $url")
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val LONGEST_WAIT: Duration = Duration.ofMinutes(3)
    }
}
