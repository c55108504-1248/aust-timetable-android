package cn.aust.mytimetable

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

internal data class AppUpdateInfo(
    val versionCode: Int?,
    val versionName: String,
    val displayVersionName: String = versionName,
    val isPrerelease: Boolean = false,
    val minSupportedCode: Int = 0,
    val forceUpdate: Boolean = false,
    val changelog: String,
    val apkSizeText: String = "",
    val primaryDownloadUrl: String,
    val githubDownloadUrl: String,
    val releasePageUrl: String = AppUpdateChecker.GITHUB_RELEASES_LATEST_PAGE,
    val rollbackVersionName: String = AppUpdateChecker.STABLE_ROLLBACK_VERSION,
    val rollbackDownloadUrl: String = AppUpdateChecker.STABLE_ROLLBACK_MIRROR_APK_URL,
    val rollbackReleasePageUrl: String = AppUpdateChecker.STABLE_ROLLBACK_RELEASE_PAGE,
) {
    fun isMandatoryFor(localVersionCode: Int): Boolean =
        !isPrerelease && (forceUpdate || (minSupportedCode > 0 && localVersionCode < minSupportedCode))

    fun isNewerThan(localVersionCode: Int, localVersionName: String): Boolean {
        val semCmp = AppUpdateChecker.compareSemVer(versionName, localVersionName)
        if (semCmp > 0) return true
        if (semCmp < 0) return false
        return versionCode != null && versionCode > localVersionCode
    }
}

internal sealed interface UpdateCheckOutcome {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckOutcome
    data class UpToDate(val currentVersionName: String) : UpdateCheckOutcome
    data class Failed(val message: String) : UpdateCheckOutcome
}

internal fun interface UpdateHttpTransport {
    fun get(url: String, timeoutMs: Int): String
}

internal object AppUpdateChecker {
    private const val REPO = "c55108504-1248/aust-timetable-android"
    const val GITHUB_RELEASES_LATEST_PAGE = "https://github.com/$REPO/releases/latest"
    const val STABLE_ROLLBACK_VERSION = "2.0.4"
    const val STABLE_ROLLBACK_RELEASE_PAGE = "https://github.com/$REPO/releases/tag/v$STABLE_ROLLBACK_VERSION"
    const val STABLE_ROLLBACK_MIRROR_APK_URL =
        "https://gh-proxy.com/https://github.com/$REPO/releases/download/v$STABLE_ROLLBACK_VERSION/aust-timetable-v$STABLE_ROLLBACK_VERSION.apk"
    private const val GITHUB_LATEST_API_URL = "https://api.github.com/repos/$REPO/releases/latest"
    private const val RAW_VERSION_URL = "https://raw.githubusercontent.com/$REPO/main/version.json"
    private const val GH_PROXY_PREFIX = "https://gh-proxy.com/"
    private const val MAX_JSON_BYTES = 256 * 1024

    @Volatile
    var autoCheckedThisProcess: Boolean = false

    val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "aust-update-checker").apply { isDaemon = true }
    }

    private val defaultTransport = UpdateHttpTransport { url, timeoutMs ->
        val conn = URL(url).openConnection() as HttpsURLConnection
        try {
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs + 1_000
            conn.useCaches = false
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Cache-Control", "no-cache")
            conn.setRequestProperty("User-Agent", "AUST-Timetable-Android")
            val code = conn.responseCode
            if (code != 200) throw IOException("HTTP $code")
            conn.inputStream.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (true) {
                    val n = stream.read(buf)
                    if (n < 0) break
                    if (out.size() + n > MAX_JSON_BYTES) throw IOException("Response too large")
                    out.write(buf, 0, n)
                }
                out.toString("UTF-8")
            }
        } finally {
            conn.disconnect()
        }
    }

    fun manifestUrls(cacheBusterMinute: Long): List<String> = listOf(
        "https://gh-proxy.com/$RAW_VERSION_URL?t=$cacheBusterMinute",
        "https://ghfast.top/$RAW_VERSION_URL?t=$cacheBusterMinute",
        "https://testingcf.jsdelivr.net/gh/$REPO@main/version.json",
        "https://gcore.jsdelivr.net/gh/$REPO@main/version.json",
    )

    fun check(
        localVersionCode: Int,
        localVersionName: String,
        transport: UpdateHttpTransport = defaultTransport,
        nowMillis: Long = System.currentTimeMillis(),
    ): UpdateCheckOutcome {
        val minuteBucket = nowMillis / 60_000L
        var manifestInfo: AppUpdateInfo? = null
        for (url in manifestUrls(minuteBucket)) {
            val parsed = runCatching {
                parseVersionManifest(transport.get(url, 4_500))
            }.getOrNull()
            if (parsed != null) {
                manifestInfo = parsed
                break
            }
        }

        if (manifestInfo != null && manifestInfo.isNewerThan(localVersionCode, localVersionName)) {
            return UpdateCheckOutcome.UpdateAvailable(manifestInfo)
        }

        // Also probe GitHub Releases API (real-time, 0s cache) in case CDN hasn't refreshed yet
        // or a new release was published on GitHub Web UI without editing version.json.
        val releaseInfo = runCatching {
            parseGithubLatestRelease(transport.get(GITHUB_LATEST_API_URL, 4_000))
        }.getOrNull()

        if (releaseInfo != null && releaseInfo.isNewerThan(localVersionCode, localVersionName)) {
            return UpdateCheckOutcome.UpdateAvailable(releaseInfo)
        }

        return if (manifestInfo != null || releaseInfo != null) {
            UpdateCheckOutcome.UpToDate(normalizeVersion(localVersionName))
        } else {
            UpdateCheckOutcome.Failed("暂时无法连接更新节点，请检查网络或直接前往 GitHub 发布页查看。")
        }
    }

    fun parseVersionManifest(body: String): AppUpdateInfo {
        val obj = JsonParser.parseString(body).asJsonObject
        val rawName = obj.optString("versionName")
        val displayName = rawName.trim().removePrefix("v").removePrefix("V").trim()
        val normalizedName = normalizeVersion(rawName)
        require(normalizedName.isNotBlank() && parseSemVer(normalizedName).isNotEmpty()) { "Invalid versionName" }

        val versionCode = obj.optInt("versionCode")
        val isPrerelease = obj.optBool("prerelease", false) || isPrereleaseTag(displayName)
        val minSupportedCode = obj.optInt("minSupportedCode") ?: 0
        val forceUpdate = obj.optBool("forceUpdate", false)
        val apkSize = obj.optString("apkSize")
        val changelog = cleanChangelog(obj.optString("changelog")).ifBlank {
            "修复已知问题并优化使用体验，建议升级至最新版本。"
        }
        val releasePage = obj.optHttpsUrl("releasePageUrl") ?: GITHUB_RELEASES_LATEST_PAGE
        val githubApk = obj.optHttpsUrl("githubApkUrl") ?: releasePage
        val primaryApk = obj.optHttpsUrl("apkUrl")
            ?: if (githubApk != releasePage && !githubApk.startsWith(GH_PROXY_PREFIX)) {
                "$GH_PROXY_PREFIX$githubApk"
            } else {
                releasePage
            }
        val rollbackVersion = obj.optString("rollbackVersionName").ifBlank { STABLE_ROLLBACK_VERSION }
        val rollbackApk = obj.optHttpsUrl("rollbackApkUrl") ?: STABLE_ROLLBACK_MIRROR_APK_URL
        val rollbackPage = obj.optHttpsUrl("rollbackReleasePageUrl") ?: STABLE_ROLLBACK_RELEASE_PAGE

        return AppUpdateInfo(
            versionCode = versionCode,
            versionName = normalizedName,
            displayVersionName = displayName.ifBlank { normalizedName },
            isPrerelease = isPrerelease,
            minSupportedCode = minSupportedCode,
            forceUpdate = forceUpdate,
            changelog = changelog,
            apkSizeText = apkSize,
            primaryDownloadUrl = primaryApk,
            githubDownloadUrl = githubApk,
            releasePageUrl = releasePage,
            rollbackVersionName = rollbackVersion,
            rollbackDownloadUrl = rollbackApk,
            rollbackReleasePageUrl = rollbackPage,
        )
    }

    fun parseGithubLatestRelease(body: String): AppUpdateInfo {
        val obj = JsonParser.parseString(body).asJsonObject
        require(!obj.optBool("draft", false) && !obj.optBool("prerelease", false)) { "Skip draft/prerelease" }
        val tagName = normalizeVersion(obj.optString("tag_name"))
        require(tagName.isNotBlank() && parseSemVer(tagName).isNotEmpty()) { "Invalid tag_name" }

        val htmlUrl = obj.optHttpsUrl("html_url") ?: GITHUB_RELEASES_LATEST_PAGE
        var apkUrl: String? = null
        var apkSizeText = ""

        val assets = obj.get("assets")?.takeIf { it.isJsonArray }?.asJsonArray
        if (assets != null) {
            val apkObjects = assets.mapNotNull { el ->
                val a = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val name = a.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) a else null
            }
            // Prefer versioned APK asset (e.g. aust-timetable-v2.0.3.apk) for size/link accuracy, fallback to any .apk
            val chosen = apkObjects.firstOrNull { !it.optString("name").contains("latest", ignoreCase = true) }
                ?: apkObjects.firstOrNull()
            if (chosen != null) {
                apkUrl = chosen.optHttpsUrl("browser_download_url")
                val bytes = chosen.optLong("size") ?: 0L
                if (bytes > 0L) {
                    apkSizeText = String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
                }
            }
        }

        val githubDownload = apkUrl ?: htmlUrl
        val primaryDownload = if (apkUrl != null) "$GH_PROXY_PREFIX$apkUrl" else htmlUrl
        val changelog = cleanChangelog(obj.optString("body")).ifBlank {
            "发布新版本 v$tagName，建议下载覆盖更新。"
        }

        return AppUpdateInfo(
            versionCode = null,
            versionName = tagName,
            minSupportedCode = 0,
            forceUpdate = false,
            changelog = changelog,
            apkSizeText = apkSizeText,
            primaryDownloadUrl = primaryDownload,
            githubDownloadUrl = githubDownload,
            releasePageUrl = htmlUrl,
        )
    }

    fun isPrereleaseTag(rawVersionName: String): Boolean {
        val lower = rawVersionName.lowercase(Locale.ROOT)
        return lower.contains("-beta") || lower.contains("-rc") || lower.contains("-alpha")
    }

    fun normalizeVersion(raw: String): String =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .trim()

    fun parseSemVer(version: String): List<Int> {
        val cleaned = normalizeVersion(version)
        if (cleaned.isBlank()) return emptyList()
        val parts = cleaned.split(".")
        if (parts.any { it.isBlank() || it.any { ch -> !ch.isDigit() } }) return emptyList()
        return parts.mapNotNull { it.toIntOrNull() }
    }

    fun compareSemVer(a: String, b: String): Int {
        val pa = parseSemVer(a)
        val pb = parseSemVer(b)
        if (pa.isEmpty() || pb.isEmpty()) return 0
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun cleanChangelog(raw: String): String =
        raw.replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()
            .map { line ->
                line.trimEnd()
                    .replace(Regex("^#{1,4}\\s+"), "")
                    .replace("**", "")
                    .replace("`", "")
            }
            .filterNot { line ->
                line.trimStart('-', '*', '•', ' ').startsWith("SHA-256", ignoreCase = true)
            }
            .joinToString("\n")
            .trim()

    fun localVersion(context: Context): Pair<Int, String> = runCatching {
        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkg.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pkg.versionCode
        }
        val name = normalizeVersion(pkg.versionName ?: "2.0.3").ifBlank { "2.0.3" }
        code to name
    }.getOrElse { 23 to "2.0.3" }

    fun localDisplayVersion(context: Context): String = runCatching {
        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
        (pkg.versionName ?: "2.0.3").trim().removePrefix("v").removePrefix("V").removeSuffix("-debug").ifBlank { "2.0.3" }
    }.getOrElse { "2.0.3" }

    fun openHttpsUrl(context: Context, url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase(Locale.ROOT) != "https") return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun JsonObject.optString(key: String): String {
        val el = get(key) ?: return ""
        if (el.isJsonNull || !el.isJsonPrimitive) return ""
        return el.asString.trim()
    }

    private fun JsonObject.optHttpsUrl(key: String): String? =
        optString(key).takeIf { it.startsWith("https://", ignoreCase = true) }

    private fun JsonObject.optInt(key: String): Int? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asInt }.getOrNull()
    }

    private fun JsonObject.optLong(key: String): Long? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asLong }.getOrNull()
    }

    private fun JsonObject.optBool(key: String, defaultValue: Boolean): Boolean {
        val el = get(key) ?: return defaultValue
        if (el.isJsonNull || !el.isJsonPrimitive) return defaultValue
        val p = el.asJsonPrimitive
        if (p.isBoolean) return p.asBoolean
        return when (p.asString.trim().lowercase(Locale.ROOT)) {
            "true", "1" -> true
            "false", "0" -> false
            else -> defaultValue
        }
    }
}

internal class AppUpdateController(
    val localVersionCode: Int,
    val localVersionName: String,
    val localDisplayVersionName: String,
    private val context: Context,
) {
    val isLocalPrerelease: Boolean = AppUpdateChecker.isPrereleaseTag(localDisplayVersionName)
    private val prefs = context.getSharedPreferences("app_update", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())

    var checking by mutableStateOf(false)
        private set
    var availableUpdate by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var dialogUpdate by mutableStateOf<AppUpdateInfo?>(null)
        private set
    var feedbackMessage by mutableStateOf<String?>(null)
        private set

    fun triggerCheck(manual: Boolean) {
        if (checking) return
        if (manual) {
            val cached = availableUpdate
            if (cached != null) {
                dialogUpdate = cached
                return
            }
        }
        checking = true
        AppUpdateChecker.executor.execute {
            val outcome = AppUpdateChecker.check(localVersionCode, localVersionName)
            mainHandler.post {
                checking = false
                when (outcome) {
                    is UpdateCheckOutcome.UpdateAvailable -> {
                        val info = outcome.info
                        availableUpdate = info
                        val ignored = prefs.getString("ignored_version", null)
                        val mandatory = info.isMandatoryFor(localVersionCode)
                        if (manual || mandatory || ignored != info.displayVersionName) {
                            dialogUpdate = info
                        }
                    }
                    is UpdateCheckOutcome.UpToDate -> {
                        availableUpdate = null
                        if (manual) {
                            feedbackMessage = "当前已是最新版本（v$localDisplayVersionName）。"
                        }
                    }
                    is UpdateCheckOutcome.Failed -> {
                        if (manual) {
                            feedbackMessage = outcome.message
                        }
                    }
                }
            }
        }
    }

    fun dismissForNow() {
        dialogUpdate = null
    }

    fun ignoreThisVersion(versionName: String) {
        prefs.edit().putString("ignored_version", versionName).apply()
        dialogUpdate = null
    }

    fun clearFeedback() {
        feedbackMessage = null
    }

    fun openUrl(url: String) {
        if (!AppUpdateChecker.openHttpsUrl(context, url)) {
            feedbackMessage = "未找到可用的系统浏览器，请手动访问 GitHub 下载最新版。"
        }
    }
}

@Composable
internal fun rememberAppUpdateController(): AppUpdateController {
    val context = LocalContext.current
    val controller = remember(context) {
        val (code, name) = AppUpdateChecker.localVersion(context.applicationContext)
        val displayName = AppUpdateChecker.localDisplayVersion(context.applicationContext)
        AppUpdateController(code, name, displayName, context.applicationContext)
    }
    LaunchedEffect(Unit) {
        if (!AppUpdateChecker.autoCheckedThisProcess) {
            AppUpdateChecker.autoCheckedThisProcess = true
            controller.triggerCheck(manual = false)
        }
    }
    return controller
}

@Composable
internal fun AppUpdateOverlays(controller: AppUpdateController) {
    val palette = LocalAppPalette.current

    controller.dialogUpdate?.let { info ->
        val mandatory = info.isMandatoryFor(controller.localVersionCode)
        Dialog(onDismissRequest = { if (!mandatory) controller.dismissForNow() }) {
            Surface(
                shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
                color = palette.surfaceContainerHigh,
                border = if (palette.isClassic) BorderStroke(0.8.dp, palette.outlineVariant) else null,
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (info.isPrerelease) {
                                    "发现测试版本 v${info.displayVersionName}"
                                } else {
                                    "发现新版本 v${info.displayVersionName}"
                                },
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                style = TabularNumberStyle,
                                color = palette.textPrimary,
                            )
                            Text(
                                "当前 v${controller.localDisplayVersionName} · 直接覆盖安装不丢课表与登录态",
                                fontSize = 11.5.sp,
                                style = TabularNumberStyle,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        val badgeLabel = when {
                            mandatory -> "重要修复"
                            info.isPrerelease && info.apkSizeText.isNotBlank() -> info.apkSizeText
                            info.isPrerelease -> "测试版"
                            info.apkSizeText.isNotBlank() -> info.apkSizeText
                            else -> "新版"
                        }
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = if (mandatory || info.isPrerelease) palette.urgentBg else palette.primaryContainer,
                        ) {
                            Text(
                                badgeLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                style = TabularNumberStyle,
                                color = if (mandatory || info.isPrerelease) palette.urgentText else palette.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (info.isPrerelease) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.primaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "公测提示：此版本为抢先测试版，非强制升级，可自由选择体验或暂不安装；安装后也可在设置内切回经典风格或导出备份回退至 v${info.rollbackVersionName} 稳定版。",
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = palette.onPrimaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        ) {
                            Text(
                                "更新内容",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                info.changelog,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = palette.textPrimary,
                            )
                        }
                    }

                    Button(
                        onClick = { controller.openUrl(info.primaryDownloadUrl) },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = palette.onPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(
                            if (info.isPrerelease) "下载体验测试版（国内加速直链）" else "高速下载更新（国内加速直链）",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }

                    OutlinedButton(
                        onClick = { controller.openUrl(info.releasePageUrl) },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                    ) {
                        Text("备用：前往 GitHub 发布页下载", fontSize = 13.sp)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (!mandatory) {
                            TextButton(onClick = { controller.ignoreThisVersion(info.displayVersionName) }) {
                                Text(
                                    if (info.isPrerelease) "忽略此测试版" else "忽略此版本",
                                    fontSize = 12.sp,
                                    color = palette.textMuted,
                                )
                            }
                        }
                        TextButton(onClick = { controller.dismissForNow() }) {
                            Text(
                                when {
                                    mandatory -> "稍后处理"
                                    info.isPrerelease -> "暂不安装"
                                    else -> "稍后提醒"
                                },
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    controller.feedbackMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = controller::clearFeedback,
            shape = RoundedCornerShape(if (palette.isClassic) 22.dp else 28.dp),
            containerColor = palette.surfaceContainerHigh,
            title = { Text("检查更新", fontWeight = FontWeight.SemiBold) },
            text = { Text(msg, color = palette.textSecondary) },
            confirmButton = {
                Button(
                    onClick = controller::clearFeedback,
                    shape = androidx.compose.foundation.shape.CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary,
                    ),
                ) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = {
                    controller.clearFeedback()
                    controller.openUrl(AppUpdateChecker.GITHUB_RELEASES_LATEST_PAGE)
                }) {
                    Text("打开 GitHub 发布页", color = palette.primary)
                }
            },
        )
    }
}
