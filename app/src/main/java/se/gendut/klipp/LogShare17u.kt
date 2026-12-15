package se.gendut.klipp

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore

/**
 * Klipp Lab: "Share log" (Settings → About). The app's log ([CrashReport.logText]) is saved as a text file in
 * Download/Klipp Lab and handed to the phone's share sheet (Telegram, e-mail…), so a user without adb can send it with
 * a bug report. Nothing is sent by the app itself.
 */
object LogShare17u {
    /** Blocking (writes a file) - call off the main thread; returns the file's address or null. */
    fun save(c: Context): Uri? = runCatching {
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "klipp-lab-log-$stamp.txt")
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Klipp Lab")
        }
        val uri = c.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        c.contentResolver.openOutputStream(uri)?.use { it.write(CrashReport.logText(c).toByteArray()) } ?: return null
        CrashReport.note("log saved: Download/Klipp Lab/klipp-lab-log-$stamp.txt")
        uri
    }.onFailure { CrashReport.note("log not saved: ${it.javaClass.simpleName}: ${it.message}") }.getOrNull()

    fun shareIntent(uri: Uri): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Klipp Lab log").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)
}
