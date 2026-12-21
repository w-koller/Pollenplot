package io.github.wkoller.pollenplot.seed

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.wkoller.pollenplot.ml.Bitmaps
import java.io.File

/** The apps a round is sent to: Claude, Gemini, or any app the user picks. */
enum class SeedTarget(val packageName: String?) {
    CLAUDE("com.anthropic.claude"),
    GEMINI("com.google.android.apps.bard"),
    OTHER(null),
    ;

    fun installed(context: Context): Boolean {
        val name = packageName ?: return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(name, 0)
            }
        }.isSuccess
    }
}

/**
 * The copies of a round's photos that go to the assistant, and the intent that sends them with the prompt.
 *
 * A copy is the photo no more than [SHARE_SIDE] pixels across its longer side, which is about what Claude and Gemini
 * look at anyway, with its number in a white box in the top-left corner, so the assistant can name it whatever order its
 * app keeps the photos in. It is written as a new JPEG, which carries none of the original's details, its location
 * among them.
 */
object SeedShare {
    /** The longest side of a shared copy, in pixels. Pollenplot's choice. */
    const val SHARE_SIDE = 1_600

    fun writeCopy(photo: Bitmap, number: Int, file: File) {
        val copy = Bitmaps.scaleDown(photo, SHARE_SIDE).copy(Bitmap.Config.ARGB_8888, true)
        stamp(copy, number)
        file.parentFile?.mkdirs()
        file.outputStream().use { check(copy.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)) { "The copy could not be saved" } }
    }

    /** Draws [number] in a white box in the top-left corner, a tenth of the shorter side high. */
    fun stamp(bitmap: Bitmap, number: Int) {
        val canvas = Canvas(bitmap)
        val height = minOf(bitmap.width, bitmap.height) / 10f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = height * 0.7f
            typeface = Typeface.DEFAULT_BOLD
        }
        val text = number.toString()
        val margin = height / 4
        val box = RectF(margin, margin, margin + paint.measureText(text) + height / 2, margin + height)
        canvas.drawRoundRect(box, height / 6, height / 6, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        canvas.drawRoundRect(box, height / 6, height / 6, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = height / 20 })
        canvas.drawText(text, box.left + height / 4, box.bottom - height * 0.25f, paint)
    }

    /** The intent that sends [files] and [prompt] to [target], with read access to the copies and nothing else. */
    fun intent(context: Context, files: List<File>, prompt: String, target: SeedTarget): Intent {
        val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) })
        val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris.single()) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_TEXT, prompt)
            clipData = uris.drop(1).fold(ClipData.newUri(context.contentResolver, "photo", uris.first())) { clip, uri -> clip.apply { addItem(ClipData.Item(uri)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            target.packageName?.let(::setPackage)
        }
        return if (target == SeedTarget.OTHER) Intent.createChooser(send, null) else send
    }

    private const val JPEG_QUALITY = 90
}
