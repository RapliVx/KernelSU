package me.weishu.kernelsu.ui.webui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger

class WebUIDownloadInterface(
    private val context: Context,
    private val webView: WebView,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
        ?: error("Notification service is unavailable")

    companion object {
        private const val CHANNEL_ID = "webui_downloads"
        private const val NOTIFICATION_ID_BASE = 300000
        private val notificationIds = AtomicInteger(0)
    }

    @JavascriptInterface
    fun openExternal(url: String) {
        val uri = url.toUri()
        if (uri.scheme != "http" && uri.scheme != "https") return

        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { Log.e("WebUIDownload", "Failed to open external URL", it) }
    }

    @JavascriptInterface
    fun save(base64: String, fileName: String?) {
        val displayName = sanitizeWebUIDownloadFileName(fileName)
        val mimeType = resolveDownloadMimeType(displayName, null)
        val notificationId = NOTIFICATION_ID_BASE + notificationIds.incrementAndGet()
        ensureNotificationChannel()
        notify(notificationId, buildProgressNotification(displayName))

        scope.launch(start = CoroutineStart.ATOMIC) {
            try {
                val decoded = Base64.decode(base64, Base64.DEFAULT)
                val uri = ByteArrayInputStream(decoded).use { writeDownload(displayName, mimeType, it) }
                notify(notificationId, buildCompletionNotification(displayName, mimeType, uri))
                postToast(context.getString(R.string.download_complete_content, displayName))
            } catch (error: Exception) {
                Log.e("WebUIDownload", "Failed to save $displayName", error)
                notify(notificationId, buildFailureNotification(displayName))
                postToast(context.getString(R.string.download_failed_content, displayName))
            }
        }
    }

    fun saveChunkedDownload(downloadId: String): Boolean {
        val completed = BlobDownloadHandler.takeCompletedDownload(downloadId) ?: return false
        val displayName = sanitizeWebUIDownloadFileName(completed.fileName)
        val mimeType = resolveDownloadMimeType(displayName, completed.mimeType)
        val notificationId = NOTIFICATION_ID_BASE + notificationIds.incrementAndGet()
        ensureNotificationChannel()
        notify(notificationId, buildProgressNotification(displayName))

        scope.launch(start = CoroutineStart.ATOMIC) {
            try {
                val uri = completed.file.inputStream().use { writeDownload(displayName, mimeType, it) }
                notify(notificationId, buildCompletionNotification(displayName, mimeType, uri))
                postToast(context.getString(R.string.download_complete_content, displayName))
            } catch (error: Exception) {
                Log.e("WebUIDownload", "Failed to save $displayName", error)
                notify(notificationId, buildFailureNotification(displayName))
                postToast(context.getString(R.string.download_failed_content, displayName))
            } finally {
                completed.file.delete()
            }
        }
        return true
    }

    @JavascriptInterface
    fun startChunkedDownload(fileName: String?, mimeType: String?): String {
        return runCatching {
            BlobDownloadHandler.registerBlobDownload(
                sanitizeWebUIDownloadFileName(fileName),
                mimeType,
                context.cacheDir,
            )
        }.onFailure { Log.e("WebUIDownload", "Failed to start chunked download", it) }
            .getOrDefault("")
    }

    @JavascriptInterface
    fun writeDownloadChunk(downloadId: String, base64Chunk: String): Boolean =
        BlobDownloadHandler.writeChunk(downloadId, base64Chunk)

    @JavascriptInterface
    fun completeChunkedDownload(downloadId: String): Boolean =
        BlobDownloadHandler.completeDownload(downloadId)

    @JavascriptInterface
    fun cancelChunkedDownload(downloadId: String) {
        BlobDownloadHandler.cancelDownload(downloadId)
    }

    fun destroy() {
        scope.cancel()
        BlobDownloadHandler.cleanup()
    }

    private fun writeDownload(fileName: String, mimeType: String, source: InputStream): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var pendingUri: Uri? = null
            try {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val uri = context.contentResolver.insert(collection, values)
                    ?: error("Failed to create download")
                pendingUri = uri
                val output = context.contentResolver.openOutputStream(uri)
                    ?: error("Failed to open download")
                output.use { stream ->
                    writeWebUIDownload(source, stream)
                }
                val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                if (context.contentResolver.update(uri, published, null, null) != 1) {
                    error("Failed to publish download")
                }
                return uri
            } catch (error: Exception) {
                pendingUri?.let { context.contentResolver.delete(it, null, null) }
                throw error
            }
        }

        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: error("Downloads directory is unavailable")
        val outputFile = resolveWebUIDownloadFile(directory, fileName)
        writeWebUIDownload(outputFile, source)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outputFile)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.download_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
        }
    }

    private fun buildProgressNotification(fileName: String) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.download_progress_title, fileName))
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setSilent(true)
            .build()

    private fun buildCompletionNotification(fileName: String, mimeType: String, uri: Uri) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.download_complete_title))
            .setContentText(context.getString(R.string.download_complete_content, fileName))
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(
                context,
                notificationIds.get(),
                Intent.createChooser(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    context.getString(R.string.open),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ))
            .build()

    private fun buildFailureNotification(fileName: String) =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.download_failed_title))
            .setContentText(context.getString(R.string.download_failed_content, fileName))
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .build()

    private fun postToast(message: String) {
        webView.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }

    private fun notify(id: Int, notification: android.app.Notification) {
        runCatching { notificationManager.notify(id, notification) }
            .onFailure { Log.w("WebUIDownload", "Notification permission is unavailable", it) }
    }
}
