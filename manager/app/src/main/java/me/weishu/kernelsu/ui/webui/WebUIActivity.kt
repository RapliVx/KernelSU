package me.weishu.kernelsu.ui.webui

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import me.weishu.kernelsu.ui.theme.KernelSUTheme
import me.weishu.kernelsu.ui.util.createRootShell
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel
import java.io.File
import androidx.core.net.toUri

@SuppressLint("SetJavaScriptEnabled")
class WebUIActivity : ComponentActivity() {
    companion object {
        private const val DOMAIN = "mui.kernelsu.org"
        private const val KSU_SCHEME = "ksu"
        private const val ICON_HOST = "icon"
        private const val INTERNAL_BLOB_DOWNLOAD_HOST = "blob-download.kernelsu.internal"
    }

    private lateinit var webviewInterface: WebViewInterface
    private lateinit var webUIDownloadInterface: WebUIDownloadInterface
    private var webView: WebView? = null
    private var rootShell: Shell? = null
    @Volatile
    private var insets: Insets = Insets(0, 0, 0, 0)
    private var insetsContinuation: CancellableContinuation<Unit>? = null
    private lateinit var fileChooserLauncher: ActivityResultLauncher<Intent>
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {

        // Enable edge to edge
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        super.onCreate(savedInstanceState)

        setContent {
            KernelSUTheme {
                Box(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingIndicator()
                }
            }
        }

        lifecycleScope.launch {
            if (SuperUserViewModel.apps.isEmpty()) {
                SuperUserViewModel().fetchAppList()
            }
            setupWebView()
        }

        fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                var uris: Array<Uri>? = null
                data?.dataString?.let {
                    uris = arrayOf(it.toUri())
                }
                data?.clipData?.let { clipData ->
                    uris = Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
                }
                filePathCallback?.onReceiveValue(uris)
                filePathCallback = null
            } else {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = null
            }
        }
    }

    private suspend fun setupWebView() {
        val moduleId = intent.getStringExtra("id")!!
        val name = intent.getStringExtra("name")!!
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            @Suppress("DEPRECATION")
            setTaskDescription(ActivityManager.TaskDescription("KernelSU - $name"))
        } else {
            val taskDescription = ActivityManager.TaskDescription.Builder().setLabel("KernelSU - $name").build()
            setTaskDescription(taskDescription)
        }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val enableWebDebugging = prefs.getBoolean("enable_web_debugging", false)
        WebView.setWebContentsDebuggingEnabled(enableWebDebugging)

        val moduleDir = "/data/adb/modules/${moduleId}"
        val webRoot = File("${moduleDir}/webroot")
        val rootShell = createRootShell(true).also { this.rootShell = it }
        insets = Insets(0, 0, 0, 0)

        this.webView = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            val density = resources.displayMetrics.density

            ViewCompat.setOnApplyWindowInsetsListener(this) { _, windowInsets ->
                val inset = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                insets = Insets(
                    top = (inset.top / density).toInt(),
                    bottom = (inset.bottom / density).toInt(),
                    left = (inset.left / density).toInt(),
                    right = (inset.right / density).toInt()
                )
                insetsContinuation?.resumeWith(Result.success(Unit))
                insetsContinuation = null
                WindowInsetsCompat.CONSUMED
            }
        }.also { setContentView(it) }

        if (insets == Insets(0, 0, 0, 0)) {
            suspendCancellableCoroutine<Unit> { cont ->
                insetsContinuation = cont
                cont.invokeOnCancellation {
                    insetsContinuation = null
                }
            }
        }

        val webViewAssetLoader = WebViewAssetLoader.Builder()
            .setDomain(DOMAIN)
            .addPathHandler(
                "/",
                SuFilePathHandler(this, webRoot, rootShell) { insets }
            )
            .build()

        val webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val url = request.url

                BlobDownloadHandler.shouldInterceptRequest(request)?.let { return it }

                // Handle ksu://icon/[packageName] to serve app icon via WebView
                if (url.scheme.equals(KSU_SCHEME, ignoreCase = true) && url.host.equals(ICON_HOST, ignoreCase = true)) {
                    val packageName = url.path?.substring(1)
                    if (!packageName.isNullOrEmpty() && packageName.matches(Regex("[a-zA-Z0-9._]+"))) {
                        val icon = AppIconUtil.loadAppIconSync(this@WebUIActivity, packageName, 512)
                        if (icon != null) {
                            val stream = java.io.ByteArrayOutputStream()
                            icon.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
                            val inputStream = java.io.ByteArrayInputStream(stream.toByteArray())
                            return WebResourceResponse("image/png", null, inputStream)
                        }
                    }
                }

                return webViewAssetLoader.shouldInterceptRequest(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (enableWebDebugging && url?.startsWith("https://$DOMAIN/") == true) {
                    view?.evaluateJavascript(
                        """(function(){
                            if(window.eruda)return;
                            var s=document.createElement('script');
                            s.src='https://$DOMAIN/internal/eruda.min.js';
                            s.onload=function(){eruda.init()};
                            document.head.appendChild(s);
                        })()""",
                        null
                    )
                }
                view?.evaluateJavascript(loadDownloadJs(), null)
            }
        }

        webView?.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            webviewInterface = WebViewInterface(this@WebUIActivity, this, moduleDir)
            addJavascriptInterface(webviewInterface, "ksu")
            webUIDownloadInterface = WebUIDownloadInterface(this@WebUIActivity, this)
            addJavascriptInterface(webUIDownloadInterface, "ksu_download")
            setWebViewClient(webViewClient)
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    this@WebUIActivity.filePathCallback = filePathCallback
                    val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
                    if (fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    try {
                        fileChooserLauncher.launch(intent)
                    } catch (_: Exception) {
                        this@WebUIActivity.filePathCallback?.onReceiveValue(null)
                        this@WebUIActivity.filePathCallback = null
                        return false
                    }
                    return true
                }
            }
            setDownloadListener { url, _, _, _, _ ->
                val downloadUri = Uri.parse(url)
                if (downloadUri.host == INTERNAL_BLOB_DOWNLOAD_HOST) {
                    downloadUri.lastPathSegment?.let(webUIDownloadInterface::saveChunkedDownload)
                } else {
                    webUIDownloadInterface.openExternal(url)
                }
            }
            loadUrl("https://mui.kernelsu.org/index.html")
        }
    }

    private fun loadDownloadJs(): String =
        assets.open("webview/download.js").bufferedReader(Charsets.UTF_8).use { it.readText() }

    override fun onDestroy() {
        super.onDestroy()
        runCatching {
            if (::webviewInterface.isInitialized) webviewInterface.destroy()
            if (::webUIDownloadInterface.isInitialized) webUIDownloadInterface.destroy()
            webView?.destroy()
            rootShell?.close()
        }
    }
}
