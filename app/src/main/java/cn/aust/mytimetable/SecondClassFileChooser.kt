package cn.aust.mytimetable

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient

internal data class WebFileChooserSpec(
    val primaryMimeType: String,
    val extraMimeTypes: List<String>,
    val allowMultiple: Boolean,
)

private val MIME_TYPE_REGEX = Regex("^[a-z0-9!#$&^_.+-]+/(\\*|[a-z0-9!#$&^_.+-]+)$")

private val DEFAULT_EXTENSION_MIME_MAP = mapOf(
    // Images
    "jpg" to "image/jpeg",
    "jpeg" to "image/jpeg",
    "png" to "image/png",
    "gif" to "image/gif",
    "webp" to "image/webp",
    "bmp" to "image/bmp",
    "heic" to "image/heic",
    "heif" to "image/heif",
    "svg" to "image/svg+xml",
    // Documents
    "pdf" to "application/pdf",
    "doc" to "application/msword",
    "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "xls" to "application/vnd.ms-excel",
    "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "ppt" to "application/vnd.ms-powerpoint",
    "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "txt" to "text/plain",
    "csv" to "text/csv",
    // Archives & media
    "zip" to "application/zip",
    "rar" to "application/vnd.rar",
    "7z" to "application/x-7z-compressed",
    "mp4" to "video/mp4",
    "mov" to "video/quicktime",
    "mp3" to "audio/mpeg",
    "wav" to "audio/wav",
    "m4a" to "audio/mp4",
)

private val COLLAPSIBLE_WILDCARD_PREFIXES = listOf("image/", "video/", "audio/", "text/")

internal fun defaultMimeTypeForExtension(extension: String): String? {
    val normalized = extension.trim().trimStart('.').lowercase()
    if (normalized.isEmpty()) return null
    return DEFAULT_EXTENSION_MIME_MAP[normalized]
}

internal fun resolveMimeTypeForExtension(extension: String): String? {
    defaultMimeTypeForExtension(extension)?.let { return it }
    val normalized = extension.trim().trimStart('.').lowercase()
    if (normalized.isEmpty()) return null
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(normalized)
}

internal fun buildWebFileChooserSpec(
    acceptTypes: Array<out String>?,
    allowMultiple: Boolean,
    extensionToMime: (String) -> String? = ::defaultMimeTypeForExtension,
): WebFileChooserSpec {
    val anySpec = WebFileChooserSpec(
        primaryMimeType = "*/*",
        extraMimeTypes = emptyList(),
        allowMultiple = allowMultiple,
    )
    if (acceptTypes.isNullOrEmpty()) return anySpec

    val tokens = buildList {
        for (entry in acceptTypes) {
            if (entry.isBlank()) continue
            for (part in entry.split(',')) {
                val trimmed = part.trim()
                if (trimmed.isNotEmpty()) add(trimmed)
            }
        }
    }
    if (tokens.isEmpty()) return anySpec

    val resolved = LinkedHashSet<String>()
    for (rawToken in tokens) {
        val token = rawToken.substringBefore(';').trim().lowercase()
        if (token.isEmpty()) continue
        if (token == "*" || token == "*/*") return anySpec

        val mime = if (token.startsWith('.')) {
            val ext = token.trimStart('.')
            if (ext.isEmpty()) return anySpec
            extensionToMime(ext)?.lowercase() ?: return anySpec
        } else {
            if (!MIME_TYPE_REGEX.matches(token)) return anySpec
            if (token == "image/jpg") "image/jpeg" else token
        }
        resolved.add(mime)
    }

    if (resolved.isEmpty()) return anySpec

    val collapsed = resolved.filterNot { candidate ->
        COLLAPSIBLE_WILDCARD_PREFIXES.any { prefix ->
            val wildcard = "${prefix}*"
            candidate != wildcard && candidate.startsWith(prefix) && wildcard in resolved
        }
    }

    return when (collapsed.size) {
        0 -> anySpec
        1 -> WebFileChooserSpec(
            primaryMimeType = collapsed[0],
            extraMimeTypes = emptyList(),
            allowMultiple = allowMultiple,
        )
        else -> WebFileChooserSpec(
            primaryMimeType = "*/*",
            extraMimeTypes = collapsed,
            allowMultiple = allowMultiple,
        )
    }
}

internal fun resolveWebFileChooserTitle(
    rawTitle: CharSequence?,
    spec: WebFileChooserSpec,
): String {
    val explicit = rawTitle?.toString()?.trim()
    if (!explicit.isNullOrEmpty()) return explicit
    val imageOnly = if (spec.extraMimeTypes.isEmpty()) {
        spec.primaryMimeType.startsWith("image/")
    } else {
        spec.extraMimeTypes.all { it.startsWith("image/") }
    }
    return if (imageOnly) "选择图片" else "选择要上传的文件"
}

internal fun <T> selectFileChooserResults(
    resultOk: Boolean,
    clipItems: List<T>,
    singleItem: T?,
    allowMultiple: Boolean,
): List<T>? {
    if (!resultOk) return null
    val raw = if (clipItems.isNotEmpty()) {
        clipItems
    } else {
        listOfNotNull(singleItem)
    }
    val deduped = raw.distinct()
    if (deduped.isEmpty()) return null
    return if (allowMultiple) deduped else listOf(deduped.first())
}

internal class PendingFileChooserRelay<T> {
    private var pendingCallback: ((T?) -> Unit)? = null
    var pendingAllowMultiple: Boolean = false
        private set

    fun begin(allowMultiple: Boolean, callback: (T?) -> Unit) {
        cancelPending()
        pendingAllowMultiple = allowMultiple
        pendingCallback = callback
    }

    fun complete(value: T?) {
        val cb = pendingCallback ?: return
        pendingCallback = null
        pendingAllowMultiple = false
        cb(value)
    }

    fun cancelPending() {
        complete(null)
    }
}

private fun buildDocumentPickerIntent(action: String, spec: WebFileChooserSpec): Intent =
    Intent(action).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = spec.primaryMimeType
        if (spec.extraMimeTypes.isNotEmpty()) {
            putExtra(Intent.EXTRA_MIME_TYPES, spec.extraMimeTypes.toTypedArray())
        }
        if (spec.allowMultiple) {
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
    }

internal fun buildWebFileChooserIntents(
    spec: WebFileChooserSpec,
    fileChooserParams: WebChromeClient.FileChooserParams?,
): List<Intent> {
    val title = resolveWebFileChooserTitle(fileChooserParams?.title, spec)
    return buildList {
        add(Intent.createChooser(buildDocumentPickerIntent(Intent.ACTION_GET_CONTENT, spec), title))
        add(Intent.createChooser(buildDocumentPickerIntent(Intent.ACTION_OPEN_DOCUMENT, spec), title))
        fileChooserParams?.createIntent()?.let { add(it) }
    }
}

internal fun extractWebFileChooserUris(
    resultCode: Int,
    data: Intent?,
    allowMultiple: Boolean,
): Array<Uri>? {
    val clipUris = buildList {
        val clip = data?.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { add(it) }
            }
        }
    }
    return selectFileChooserResults(
        resultOk = resultCode == Activity.RESULT_OK && data != null,
        clipItems = clipUris,
        singleItem = data?.data,
        allowMultiple = allowMultiple,
    )?.toTypedArray()
}
