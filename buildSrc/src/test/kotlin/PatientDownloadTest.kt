import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration

/** Downloads from a server on this machine that gives each of [answers] in turn, then the last one again. */
class PatientDownloadTest {
    @get:Rule val folder = TemporaryFolder()
    private var answers = listOf<Int>()
    private var retryAfter: String? = null
    private var asked = 0
    private val waited = mutableListOf<Long>()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/model") { exchange ->
            val code = answers[minOf(asked++, answers.lastIndex)]
            retryAfter?.let { exchange.responseHeaders.add("Retry-After", it) }
            val body = (if (code == 200) "the model" else "no").toByteArray()
            // CUT promises more than it sends, as a connection lost partway does.
            exchange.sendResponseHeaders(if (code == CUT) 200 else code, if (code == CUT) 1_000 else body.size.toLong())
            runCatching { exchange.responseBody.write(body) }
            exchange.close()
        }
        start()
    }
    private val url = "http://localhost:${server.address.port}/model"
    private val target by lazy { folder.newFile("model") }
    private val download = PatientDownload(waits = listOf(5L, 15L).map(Duration::ofSeconds), sleep = { waited += it.toSeconds() })

    @After fun stop() = server.stop(0)

    @Test
    fun `a busy server is asked again after a wait`() {
        answers = listOf(429, 503, 200)
        download.fetch(url, target)
        assertEquals("the model", target.readText())
        assertEquals(listOf(5L, 15L), waited)
    }

    @Test
    fun `a longer wait the server asks for is followed, up to a limit`() {
        answers = listOf(429, 200)
        retryAfter = "30"
        download.fetch(url, target)
        retryAfter = "86400"
        asked = 0
        download.fetch(url, target)
        assertEquals(listOf(30L, 180L), waited)
    }

    @Test
    fun `a server that stays busy fails the download in the end`() {
        answers = listOf(429)
        val error = assertThrows(IOException::class.java) { download.fetch(url, target) }
        assertTrue(error.message, "429" in error.message!!)
        assertEquals(3, asked)
    }

    @Test
    fun `a file that is not there fails at once`() {
        answers = listOf(404)
        assertThrows(IOException::class.java) { download.fetch(url, target) }
        assertEquals(1, asked)
    }

    @Test
    fun `a connection lost partway starts the file again`() {
        answers = listOf(CUT, 200)
        download.fetch(url, target)
        assertEquals("the model", target.readText())
    }

    private companion object {
        const val CUT = -1
    }
}
