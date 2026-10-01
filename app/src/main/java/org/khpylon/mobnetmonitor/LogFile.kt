package org.khpylon.mobnetmonitor

import android.content.ContentValues
import android.content.Context
import android.icu.text.MessageFormat
import android.net.Uri
import android.provider.MediaStore
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun checkLogcat(context: Context): String? {
    try {
        // Dump the crash buffer and exit
        val process = Runtime.getRuntime().exec("logcat -d -b crash")
        val bufferedReader = BufferedReader(
            InputStreamReader(process.inputStream)
        )
        val log = java.lang.StringBuilder()
        var line: String?
        while (bufferedReader.readLine().also { line = it } != null) {
            if (line!!.contains("AndroidRuntime:")) {
                log.append("${line}\n")
            }
        }

        // If we find something, write to logcat.txt file
        if (log.isNotEmpty()) {
            val inStream: InputStream = ByteArrayInputStream(
                log.toString().toByteArray(
                    StandardCharsets.UTF_8
                )
            )
            val outputFilename = writeExternalFile(
                context,
                inStream
            )

            // Clear the crash log.
            Runtime.getRuntime().exec("logcat -c")
            return MessageFormat.format(
                context.getString(R.string.logcat_crashfile_formatstring),
                outputFilename
            )
        }
    } catch (_: IOException) {
    }
    return null
}

private fun writeExternalFile(
    context: Context,
    inStream: InputStream
): String {
    val baseFilename = "mobnetman_logcat-"
    val mimeType = "text/plain"

    val time = LocalDateTime.now(ZoneId.systemDefault())
    val outputFilename =
        baseFilename + time.format(DateTimeFormatter.ofPattern("MM-dd-HH:mm:ss", Locale.US))
    try {
        val outStream: OutputStream?
        val fileCollection =
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) as Uri
        val contentValues = ContentValues()
        contentValues.put(MediaStore.Downloads.DISPLAY_NAME, outputFilename)
        contentValues.put(MediaStore.Downloads.MIME_TYPE, mimeType)
        val resolver = context.contentResolver
        val uri = resolver.insert(fileCollection, contentValues)
            ?: throw IOException("Couldn't create MediaStore Entry")
        outStream = resolver.openOutputStream(uri)
        outStream?.let {
            var len: Int
            val buffer = ByteArray(65536)
            while (inStream.read(buffer).also { len = it } != -1) {
                outStream.write(buffer, 0, len)
            }
            outStream.close()
        }
    } catch (_: IOException) {
    }
    return outputFilename
}
