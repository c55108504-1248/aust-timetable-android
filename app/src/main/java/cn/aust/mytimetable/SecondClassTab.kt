package cn.aust.mytimetable

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

const val SECOND_CLASS_URL = "https://win.9xueqi.com/#/home"

private val WX_SCAN_SHIM_JS = """
(function() {
  if (!window.__hmScanInit) {
    window.__hmScanInit = true;
    window.__hmScanCallback = null;
    window.__hmOnScanResult = function(text, err) {
      var cb = window.__hmScanCallback;
      window.__hmScanCallback = null;
      if (err) {
        if (cb && err === 'cancel' && typeof cb.cancel === 'function') {
          cb.cancel({ errMsg: 'scanQRCode:cancel' });
        } else if (cb && typeof cb.fail === 'function') {
          cb.fail({ errMsg: 'scanQRCode:fail ' + err });
        }
        return;
      }
      if (cb && typeof cb.success === 'function') {
        cb.success({ errMsg: 'scanQRCode:ok', resultStr: text });
        return;
      }
      var retInput = document.getElementById('returnValue');
      if (retInput) {
        retInput.value = text;
        retInput.click();
        return;
      }
      if (typeof text === 'string' && (text.indexOf('http://') === 0 || text.indexOf('https://') === 0)) {
        window.location.href = text;
      }
    };
  }

  function patchWx(target) {
    if (!target) return;
    target.config = function() {};
    target.ready = function(fn) {
      if (typeof fn === 'function') {
        setTimeout(function() { fn(); }, 10);
      }
    };
    target.error = function() {};
    target.hideOptionMenu = function() {};
    target.scanQRCode = function(opts) {
      window.__hmScanCallback = opts || {};
      if (window.HarmonyScanBridge && typeof window.HarmonyScanBridge.startScan === 'function') {
        window.HarmonyScanBridge.startScan();
      }
    };
  }

  if (!window.wx) {
    window.wx = {};
  }
  patchWx(window.wx);
  if (window.jWeixin) {
    patchWx(window.jWeixin);
  }
})();
""".trimIndent()

private class AndroidScanBridge(private val onStartScan: () -> Unit) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun startScan() {
        mainHandler.post { onStartScan() }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun SecondClassTab(
    visible: Boolean,
    modifier: Modifier = Modifier,
    bottomClearance: Dp = 0.dp,
) {
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var problem by remember { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var wideModeOnTablet by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val scanLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        scanning = false
        val wv = webViewRef ?: return@rememberLauncherForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(QrScannerActivity.EXTRA_SCAN_RESULT).orEmpty()
            if (scanned.isNotEmpty()) {
                val quoted = JSONObject.quote(scanned)
                wv.evaluateJavascript("window.__hmOnScanResult && window.__hmOnScanResult($quoted, null);", null)
            } else {
                wv.evaluateJavascript("window.__hmOnScanResult && window.__hmOnScanResult('', 'empty');", null)
            }
        } else {
            wv.evaluateJavascript("window.__hmOnScanResult && window.__hmOnScanResult('', 'cancel');", null)
        }
    }

    fun launchNativeScanner() {
        if (scanning) return
        scanning = true
        scanLauncher.launch(Intent(context, QrScannerActivity::class.java))
    }

    fun triggerPageScanOrNative() {
        val wv = webViewRef
        if (wv == null) {
            launchNativeScanner()
            return
        }
        wv.evaluateJavascript(WX_SCAN_SHIM_JS, null)
        val clickIconJs = """
            (function() {
              var icon = document.querySelector('.home-icon');
              if (icon) {
                icon.click();
                return 'clicked_home_icon';
              }
              return 'no_home_icon';
            })();
        """.trimIndent()
        wv.evaluateJavascript(clickIconJs) { rawResult ->
            if (rawResult == null || !rawResult.contains("clicked_home_icon")) {
                launchNativeScanner()
            } else {
                wv.postDelayed({
                    if (!scanning) {
                        launchNativeScanner()
                    }
                }, 300L)
            }
        }
    }

    val fileChooserRelay = remember { PendingFileChooserRelay<Array<Uri>>() }
    val fileChooserContract = remember { ActivityResultContracts.StartActivityForResult() }
    val fileChooserLauncher = rememberLauncherForActivityResult(fileChooserContract) { result ->
        val uris = extractWebFileChooserUris(
            resultCode = result.resultCode,
            data = result.data,
            allowMultiple = fileChooserRelay.pendingAllowMultiple,
        )
        fileChooserRelay.complete(uris)
    }
    val launchFileChooserState = rememberUpdatedState<(Intent) -> Unit> { intent ->
        fileChooserLauncher.launch(intent)
    }

    val persistentWebView = remember {
        WebView(context).apply {
            // Standard Android WebView UA — NEVER spoof MicroMessenger (triggers WeChat OAuth white-screen redirect).
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            addJavascriptInterface(AndroidScanBridge { launchNativeScanner() }, "HarmonyScanBridge")
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress
                    loading = newProgress < 100
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                ): Boolean {
                    if (filePathCallback == null) return false
                    val allowMultiple =
                        fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                    val spec = buildWebFileChooserSpec(
                        acceptTypes = fileChooserParams?.acceptTypes,
                        allowMultiple = allowMultiple,
                        extensionToMime = ::resolveMimeTypeForExtension,
                    )
                    val candidateIntents = buildWebFileChooserIntents(spec, fileChooserParams)
                    fileChooserRelay.begin(spec.allowMultiple) { uris ->
                        filePathCallback.onReceiveValue(uris)
                    }
                    var launched = false
                    for (candidate in candidateIntents) {
                        try {
                            launchFileChooserState.value.invoke(candidate)
                            launched = true
                            break
                        } catch (_: ActivityNotFoundException) {
                            // Try next picker intent
                        } catch (_: SecurityException) {
                            // Try next picker intent
                        }
                    }
                    if (launched) {
                        if (problem.isNotEmpty()) problem = ""
                    } else {
                        fileChooserRelay.cancelPending()
                        problem = "无法打开系统文件选择器，请检查系统相册或文件管理设置"
                    }
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    loading = true
                    problem = ""
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    loading = false
                    view?.evaluateJavascript(WX_SCAN_SHIM_JS, null)
                    CookieManager.getInstance().flush()
                }

                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    view?.evaluateJavascript(WX_SCAN_SHIM_JS, null)
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    if (request?.isForMainFrame == true) {
                        problem = "第二课堂页面加载失败：${error?.description ?: "网络异常"}"
                        loading = false
                    }
                }

                override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                    if (request?.isForMainFrame == true) {
                        problem = "第二课堂返回 HTTP ${errorResponse?.statusCode ?: 0}"
                        loading = false
                    }
                }

                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    problem = "第二课堂页面渲染异常，请点击刷新重试"
                    loading = false
                    return true
                }
            }
            loadUrl(SECOND_CLASS_URL)
        }.also { webViewRef = it }
    }

    DisposableEffect(Unit) {
        onDispose {
            fileChooserRelay.cancelPending()
            CookieManager.getInstance().flush()
            persistentWebView.stopLoading()
            persistentWebView.removeJavascriptInterface("HarmonyScanBridge")
            persistentWebView.destroy()
            webViewRef = null
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(palette.background)) {
        val isWideScreen = maxWidth >= 600.dp

        Column(Modifier.fillMaxSize()) {
            // Compact M3 Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .background(if (palette.isClassic) palette.surface else palette.surfaceContainerLow)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3HeaderIconButton(
                    icon = AppIcons.ArrowBack,
                    contentDescription = "网页返回",
                    onClick = {
                        if (persistentWebView.canGoBack()) {
                            persistentWebView.goBack()
                        }
                    },
                )
                Spacer(Modifier.width(2.dp))
                Column(Modifier.weight(1f)) {
                    Text("第二课堂", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    Text("win.9xueqi.com · 已桥接原生长焦扫码", fontSize = 10.5.sp, color = palette.textSecondary)
                }

                if (isWideScreen) {
                    M3TonalPillButton(
                        label = if (wideModeOnTablet) "适屏" else "宽屏",
                        onClick = { wideModeOnTablet = !wideModeOnTablet },
                    )
                    Spacer(Modifier.width(6.dp))
                }

                M3PrimaryPillButton(
                    label = if (scanning) "扫码中…" else "原生扫码",
                    leadingIcon = AppIcons.QrCodeScanner,
                    onClick = { triggerPageScanOrNative() },
                )
                Spacer(Modifier.width(2.dp))
                M3HeaderIconButton(
                    icon = AppIcons.Refresh,
                    contentDescription = "刷新第二课堂",
                    onClick = {
                        problem = ""
                        loading = true
                        persistentWebView.reload()
                    },
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = palette.outlineVariant.copy(alpha = if (palette.isClassic) 1f else 0.45f),
            )

            if (loading && progress < 100) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = palette.primary,
                    trackColor = palette.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                )
            }

            if (problem.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.urgentBg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(problem, fontSize = 12.sp, color = palette.urgentText, modifier = Modifier.weight(1f))
                    Text(
                        "重试",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                problem = ""
                                loading = true
                                persistentWebView.loadUrl(SECOND_CLASS_URL)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // On tablets (>= 600.dp), constrain WebView width to 540.dp centered by default so
            // win.9xueqi.com's `clientWidth / 720 * 20` rem script doesn't inflate mobile icons.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = bottomClearance),
                contentAlignment = Alignment.TopCenter,
            ) {
                val frameModifier = if (isWideScreen && !wideModeOnTablet) {
                    Modifier
                        .widthIn(max = 540.dp)
                        .fillMaxSize()
                        .padding(vertical = 8.dp)
                } else {
                    Modifier.fillMaxSize()
                }
                Surface(
                    shape = if (isWideScreen && !wideModeOnTablet) RoundedCornerShape(18.dp) else RoundedCornerShape(0.dp),
                    border = if (isWideScreen && !wideModeOnTablet) BorderStroke(0.8.dp, palette.outlineVariant) else null,
                    color = palette.surface,
                    modifier = frameModifier,
                ) {
                    AndroidView(
                        factory = { persistentWebView },
                        update = { view ->
                            val targetVisibility = if (visible) android.view.View.VISIBLE else android.view.View.GONE
                            if (view.visibility != targetVisibility) {
                                view.visibility = targetVisibility
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
