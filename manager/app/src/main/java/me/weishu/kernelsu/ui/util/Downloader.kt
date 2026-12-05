package me.weishu.kernelsu.ui.util

import android.annotation.SuppressLint
import android.app.DownloadManager as SystemDownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.data.registry.DownloadVerificationException
import me.weishu.kernelsu.data.registry.ExpectedFile
import me.weishu.kernelsu.data.registry.RegistryDownloadStore
import me.weishu.kernelsu.data.registry.RegistryUrls
import me.weishu.kernelsu.ui.util.isNetworkAvailable
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * @author weishu
 * @date 2023/6/22.
 */
fun download(
    url: String,
    fileName: String,
    onDownloaded: (Uri) -> Unit = {},
    onDownloading: () -> Unit = {},
    onProgress: (Int) -> Unit = {},
    onFailed: (DownloadManager.DownloadState) -> Unit = {},
) {
    onDownloading()
    DownloadManager.enqueue(
        context = ksuApp,
        url = url,
        fileName = fileName,
        onCompleted = onDownloaded,
        onFailed = onFailed,
        onProgress = onProgress,
    )
}

fun downloadVerifiedAssetInBackground(
    context: Context,
    url: String,
    fileName: String,
    expected: ExpectedFile,
    onCompleted: (Uri) -> Unit,
    onFailed: (DownloadManager.DownloadState) -> Unit = {},
    onProgress: (Int) -> Unit = {},
): Int = DownloadManager.enqueue(
    context = context,
    url = url,
    fileName = fileName,
    expected = expected,
    onCompleted = onCompleted,
    onFailed = onFailed,
    onProgress = onProgress,
)

/** Downloads a registry ZIP into app-private storage and verifies its declared size and hash. */
fun downloadVerifiedAsset(url: String, fileName: String, expected: ExpectedFile): Uri {
    if (!RegistryUrls.isAllowedReleaseDownloadUrl(url)) {
        throw DownloadVerificationException(
            DownloadVerificationException.Reason.URL_NOT_ALLOWED,
            "Registry release URL is not allowed",
        )
    }
    val request = Request.Builder().url(url).build()
    return ksuApp.okhttpClient.newCall(request).execute().use { response ->
        var hop: okhttp3.Response? = response
        while (hop != null) {
            if (!RegistryUrls.isAllowedDownloadHop(hop.request.url.toString())) {
                throw DownloadVerificationException(
                    DownloadVerificationException.Reason.URL_NOT_ALLOWED,
                    "Release redirect is not allowed",
                )
            }
            hop = hop.priorResponse
        }
        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
        val body = response.body ?: throw IOException("Empty response")
        val file = RegistryDownloadStore.download(
            input = body.byteStream(),
            root = File(ksuApp.filesDir, RegistryDownloadStore.DIR_NAME),
            expected = expected,
            fileName = fileName,
        )
        Uri.fromFile(file)
    }
}

fun checkNewVersion(): LatestVersionInfo {
    if (!isNetworkAvailable(ksuApp)) return LatestVersionInfo()
    val url = "https://api.github.com/repos/tiann/KernelSU/releases/latest"
    // default null value if failed
    val defaultValue = LatestVersionInfo()
    runCatching {
        ksuApp.okhttpClient.newCall(Request.Builder().url(url).build()).execute()
            .use { response ->
                if (!response.isSuccessful) {
                    return defaultValue
                }
                val body = response.body?.string() ?: return defaultValue
                val json = org.json.JSONObject(body)
                val changelog = json.optString("body")

                val assets = json.getJSONArray("assets")
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.getString("name")
                    if (!name.endsWith(".apk")) {
                        continue
                    }

                    val regex = Regex("v(.+?)_(\\d+)-")
                    val matchResult = regex.find(name) ?: continue
                    matchResult.groupValues[1]
                    val versionCode = matchResult.groupValues[2].toInt()
                    val downloadUrl = asset.getString("browser_download_url")

                    return LatestVersionInfo(
                        versionCode,
                        downloadUrl,
                        changelog
                    )
                }

            }
    }
    return defaultValue
}

@Composable
fun DownloadListener(context: Context, onDownloaded: (Uri) -> Unit) {
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            @SuppressLint("Range")
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == SystemDownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    val id = intent.getLongExtra(
                        SystemDownloadManager.EXTRA_DOWNLOAD_ID, -1
                    )
                    val query = SystemDownloadManager.Query().setFilterById(id)
                    val downloadManager =
                        context?.getSystemService(Context.DOWNLOAD_SERVICE) as SystemDownloadManager
                    val cursor = downloadManager.query(query)
                    if (cursor.moveToFirst()) {
                        val status = cursor.getInt(
                            cursor.getColumnIndex(SystemDownloadManager.COLUMN_STATUS)
                        )
                        if (status == SystemDownloadManager.STATUS_SUCCESSFUL) {
                            val uri = cursor.getString(
                                cursor.getColumnIndex(SystemDownloadManager.COLUMN_LOCAL_URI)
                            )
                            onDownloaded(uri.toUri())
                        }
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(SystemDownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }
}
