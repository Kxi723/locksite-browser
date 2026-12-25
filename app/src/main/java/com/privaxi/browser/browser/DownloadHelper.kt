package com.privaxi.browser.browser

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import java.net.URLDecoder
import java.util.Locale

data class PendingDownload(
    val url: String,
    val userAgent: String,
    val contentDisposition: String,
    val mimeType: String,
    val fileName: String,
    val contentLength: Long
)

object DownloadHelper {

    private val MIME_TO_EXT = mapOf(
        "application/vnd.android.package-archive" to "apk",
        "video/mp4" to "mp4",
        "video/x-matroska" to "mkv",
        "video/webm" to "webm",
        "video/quicktime" to "mov",
        "audio/mpeg" to "mp3",
        "audio/mp4" to "m4a",
        "audio/ogg" to "ogg",
        "application/pdf" to "pdf",
        "application/zip" to "zip",
        "application/x-rar-compressed" to "rar",
        "application/x-7z-compressed" to "7z",
        "image/jpeg" to "jpg",
        "image/png" to "png",
        "image/webp" to "webp",
        "image/gif" to "gif",
        "text/plain" to "txt"
    )

    private val EXT_TO_MIME = MIME_TO_EXT.entries.associate { (k, v) -> v to k }

    private val FILENAME_STAR_REGEX = Regex(
        """filename\*\s*=\s*([^']*)'[^']*'([^;\r\n]+)""",
        RegexOption.IGNORE_CASE
    )
    private val FILENAME_QUOTED_REGEX = Regex(
        """filename\s*=\s*"([^"]+)"""",
        RegexOption.IGNORE_CASE
    )
    private val FILENAME_UNQUOTED_REGEX = Regex(
        """filename\s*=\s*([^;\r\n]+)""",
        RegexOption.IGNORE_CASE
    )

    fun createPendingDownload(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long
    ): PendingDownload {
        val cleanMime = cleanMimeType(mimeType)
        val resolvedName = resolveFileName(url, contentDisposition, cleanMime)

        return PendingDownload(
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = cleanMime,
            fileName = resolvedName,
            contentLength = contentLength
        )
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "未知大小"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun sanitizeFileName(rawName: String): String {
        val cleaned = rawName.trim()
            .replace(Regex("""[\\/:*?"<>|\r\n\t]"""), "_")
            .trim('.')
        return cleaned.ifBlank { "download_file" }
    }

    fun enqueueDownload(
        context: Context,
        download: PendingDownload,
        customFileName: String? = null
    ): Result<Long> {
        val uri = runCatching { Uri.parse(download.url) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("无效的下载链接"))
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") {
            return Result.failure(IllegalArgumentException("暂不支持此协议下载 ($scheme)"))
        }

        val finalFileName = sanitizeFileName(customFileName?.takeIf { it.isNotBlank() } ?: download.fileName)
        val finalMime = resolveMimeForDownload(finalFileName, download.mimeType)

        return runCatching {
            val request = DownloadManager.Request(uri).apply {
                setTitle(finalFileName)
                setDescription("PrivaXI 下载")
                if (!finalMime.isNullOrBlank()) {
                    setMimeType(finalMime)
                }
                val cookies = CookieManager.getInstance().getCookie(download.url)
                if (!cookies.isNullOrBlank()) {
                    addRequestHeader("Cookie", cookies)
                }
                if (download.userAgent.isNotBlank()) {
                    addRequestHeader("User-Agent", download.userAgent)
                }
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    finalFileName
                )
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
        }
    }

    private fun cleanMimeType(rawMime: String?): String {
        if (rawMime.isNullOrBlank()) return ""
        return rawMime.substringBefore(";").trim().lowercase(Locale.ROOT)
    }

    private fun resolveFileName(
        url: String,
        contentDisposition: String?,
        cleanMime: String
    ): String {
        // 1. Parse Content-Disposition (RFC 5987 filename*= first, then filename=)
        extractFromContentDisposition(contentDisposition)?.let { name ->
            return ensureExtension(sanitizeFileName(name), cleanMime)
        }

        // 2. Check common filename query parameters in URL
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        if (uri != null) {
            val queryKeys = listOf("filename", "file", "name", "attname")
            for (key in queryKeys) {
                val value = uri.getQueryParameter(key)?.trim()
                if (!value.isNullOrBlank() && value.contains(".")) {
                    return ensureExtension(sanitizeFileName(decodeUrlSafe(value)), cleanMime)
                }
            }
            // Some signed CDN URLs embed content-disposition in query params
            uri.getQueryParameter("response-content-disposition")?.let { rcd ->
                extractFromContentDisposition(rcd)?.let { name ->
                    return ensureExtension(sanitizeFileName(name), cleanMime)
                }
            }

            // 3. Check last path segment if it has a real extension
            val segment = uri.lastPathSegment?.trim()
            if (!segment.isNullOrBlank() && hasValidExtension(segment)) {
                return sanitizeFileName(decodeUrlSafe(segment))
            }
        }

        // 4. Fallback to URLUtil.guessFileName, then repair .bin if MIME gives a better extension
        val fallback = runCatching {
            URLUtil.guessFileName(url, contentDisposition, cleanMime.ifBlank { null })
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "download_file"

        return ensureExtension(sanitizeFileName(fallback), cleanMime)
    }

    private fun extractFromContentDisposition(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null

        FILENAME_STAR_REGEX.find(disposition)?.let { match ->
            val charset = match.groupValues[1].trim().ifBlank { "UTF-8" }
            val encoded = match.groupValues[2].trim().trim('"')
            val decoded = runCatching { URLDecoder.decode(encoded, charset) }
                .getOrElse { decodeUrlSafe(encoded) }
            if (decoded.isNotBlank()) return decoded
        }

        FILENAME_QUOTED_REGEX.find(disposition)?.let { match ->
            val raw = match.groupValues[1].trim()
            if (raw.isNotBlank()) return decodeUrlSafe(raw)
        }

        FILENAME_UNQUOTED_REGEX.find(disposition)?.let { match ->
            val raw = match.groupValues[1].trim().trim('"')
            if (raw.isNotBlank()) return decodeUrlSafe(raw)
        }

        return null
    }

    private fun ensureExtension(fileName: String, cleanMime: String): String {
        val extFromMime = extensionFromMime(cleanMime)
        if (fileName.endsWith(".bin", ignoreCase = true) && !extFromMime.isNullOrBlank()) {
            return fileName.dropLast(4) + "." + extFromMime
        }
        if (!hasValidExtension(fileName) && !extFromMime.isNullOrBlank()) {
            return "$fileName.$extFromMime"
        }
        return fileName
    }

    private fun extensionFromMime(cleanMime: String): String? {
        if (cleanMime.isBlank() || cleanMime == "application/octet-stream") return null
        return MIME_TO_EXT[cleanMime]
            ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime)
                ?.takeIf { it.isNotBlank() && !it.equals("bin", ignoreCase = true) }
    }

    private fun resolveMimeForDownload(fileName: String, serverMime: String): String? {
        val ext = fileName.substringAfterLast(".", "").lowercase(Locale.ROOT)
        if (ext.isNotBlank() && ext != "bin") {
            val inferred = EXT_TO_MIME[ext]
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            if (!inferred.isNullOrBlank()) {
                return inferred
            }
        }
        if (serverMime.isNotBlank() && serverMime != "application/octet-stream") {
            return serverMime
        }
        return null
    }

    private fun hasValidExtension(name: String): Boolean {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot >= name.length - 1) return false
        val ext = name.substring(dot + 1)
        return ext.length in 1..10 && ext.all { it.isLetterOrDigit() }
    }

    private fun decodeUrlSafe(value: String): String {
        return if (value.contains("%")) {
            runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
        } else {
            value
        }
    }
}
