package io.github.wkoller.pollenplot.seed

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.core.content.IntentCompat
import io.github.wkoller.pollenplot.MainActivity
import io.github.wkoller.pollenplot.PollenplotApp
import io.github.wkoller.pollenplot.domain.seed.SeedParser

/**
 * Takes an answer shared with Pollenplot from Claude, Gemini or another app, as text or a file, and hands it to "Add
 * from photos" in Pollenplot's own window, so the session the user started is the one that gets it. It shows nothing
 * itself. Nothing is added from it until the user has reviewed it.
 */
class ReceiveAnswerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = answerIn(intent)
        if (!text.isNullOrBlank()) {
            (application as PollenplotApp).container.seedInbox.value = text
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_SEED),
            )
        }
        finish()
    }

    private fun answerIn(intent: Intent): String? = when (intent.action) {
        Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            ?: IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let(::read)
        Intent.ACTION_VIEW -> intent.data?.let(::read)
        else -> null
    }

    /** Reads a shared file, no more than an answer can be, so a large file is told apart rather than read whole. */
    private fun read(uri: Uri): String? = runCatching {
        contentResolver.openInputStream(uri)?.use { stream ->
            val limit = SeedParser.MAX_CHARS * MAX_BYTES_PER_CHAR + 1
            val bytes = ByteArray(limit)
            var read = 0
            while (read < limit) {
                val n = stream.read(bytes, read, limit - read)
                if (n < 0) break
                read += n
            }
            String(bytes, 0, read, Charsets.UTF_8)
        }
    }.getOrNull()

    private companion object {
        const val MAX_BYTES_PER_CHAR = 4
    }
}
