package me.weishu.kernelsu.ui.webui

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.URLConnection

private const val DEFAULT_WEBUI_DOWNLOAD_NAME = "download.bin"

internal fun resolveDownloadMimeType(fileName: String, providedMimeType: String?): String =
    providedMimeType?.trim()?.takeIf { it.isNotEmpty() }
        ?: URLConnection.guessContentTypeFromName(fileName)
        ?: "application/octet-stream"

internal fun resolveWebUIDownloadFile(downloadsDir: File, requestedFileName: String?): File {
    val fileName = sanitizeWebUIDownloadFileName(requestedFileName)
    var file = File(downloadsDir, fileName)
    val name = fileName.substringBeforeLast('.', fileName)
    val extension = if (fileName.contains('.')) ".${fileName.substringAfterLast('.')}" else ""
    var counter = 1
    while (file.exists()) {
        file = File(downloadsDir, "$name ($counter)$extension")
        counter++
    }
    return file
}

internal fun sanitizeWebUIDownloadFileName(requestedFileName: String?): String {
    val trimmed = requestedFileName?.trim().orEmpty()
    if (trimmed.isEmpty()) return DEFAULT_WEBUI_DOWNLOAD_NAME

    val candidate = trimmed
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("[\\u0000-\\u001F\\u007F]"), "_")
        .replace(Regex("[/\\\\:*?\"<>|]"), "_")
        .trim()

    if (candidate.isEmpty() || candidate == "." || candidate == "..") {
        return DEFAULT_WEBUI_DOWNLOAD_NAME
    }

    return candidate.take(255).ifEmpty { DEFAULT_WEBUI_DOWNLOAD_NAME }
}

internal fun writeWebUIDownload(
    target: File,
    source: InputStream,
    outputStreamFactory: (File) -> OutputStream = ::FileOutputStream,
    onBytesWritten: (Long) -> Unit = {},
): Long {
    target.parentFile?.mkdirs()
    return outputStreamFactory(target).use { output ->
        writeWebUIDownload(source, output, onBytesWritten)
    }
}

internal fun writeWebUIDownload(
    source: InputStream,
    output: OutputStream,
    onBytesWritten: (Long) -> Unit = {},
): Long {
    output.buffered(64 * 1024).use { bufferedOutput ->
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        while (true) {
            val read = source.read(buffer)
            if (read == -1) {
                break
            }
            bufferedOutput.write(buffer, 0, read)
            total += read
            onBytesWritten(total)
        }
        bufferedOutput.flush()
        return total
    }
}
