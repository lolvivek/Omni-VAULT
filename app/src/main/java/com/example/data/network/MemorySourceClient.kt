package com.example.data.network

import com.example.domain.model.MemorySourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

class MemorySourceException(val code: String, override val message: String) : Exception(message)

data class FetchedMemoryDocument(
    val source: MemorySourceType,
    val name: String,
    val sourceUrl: String,
    val text: String,
)

/**
 * Fetches and normalizes public Google Drive, Google Docs, and Dropbox share links,
 * ported directly from worker/memory-source.ts.
 */
class MemorySourceClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    companion object {
        private const val MAX_SOURCE_BYTES = 512 * 1024
        const val MAX_MEMORY_CHARS = 20_000

        private val FILE_ID = Regex("""/file/(?:u/\d+/)?d/([A-Za-z0-9_-]{10,})""")
        private val DOC_ID = Regex("""/document/(?:u/\d+/)?d/([A-Za-z0-9_-]{10,})""")

        private val DOWNLOAD_HOSTS = setOf(
            "drive.google.com",
            "docs.google.com",
            "www.dropbox.com",
            "dropbox.com",
            "dl.dropboxusercontent.com",
        )
        private val DOWNLOAD_HOST_SUFFIXES = listOf("googleusercontent.com", "dropboxusercontent.com")

        private val ENTITIES = mapOf(
            "amp" to "&",
            "lt" to "<",
            "gt" to ">",
            "quot" to "\"",
            "apos" to "'",
            "nbsp" to " ",
        )
    }

    data class ResolvedSource(
        val source: MemorySourceType,
        val url: String,
        val name: String,
    )

    fun resolveMemoryLink(raw: String): ResolvedSource {
        val parsed = raw.trim().toHttpUrlOrNull()
            ?: throw MemorySourceException("invalid_url", "Paste the full link, starting with https://")

        if (parsed.scheme != "https") {
            throw MemorySourceException("invalid_url", "The link must use https.")
        }

        val host = parsed.host.lowercase()

        if (host == "drive.google.com") {
            val match = FILE_ID.find(parsed.encodedPath)
                ?: FILE_ID.find(parsed.query ?: "")
                ?: throw MemorySourceException(
                    "unsupported_link",
                    "That Google Drive link is not a file. Open the file, then Share -> Copy link.",
                )
            val id = match.groupValues[1]
            return ResolvedSource(
                source = MemorySourceType.GOOGLE_DRIVE,
                url = "https://drive.google.com/uc?export=download&id=$id",
                name = "Drive file ${id.take(8)}",
            )
        }

        if (host == "docs.google.com") {
            val match = DOC_ID.find(parsed.encodedPath)
                ?: throw MemorySourceException(
                    "unsupported_link",
                    "Only Google Docs documents can be read. Spreadsheets and slides are not supported yet.",
                )
            val id = match.groupValues[1]
            return ResolvedSource(
                source = MemorySourceType.GOOGLE_DRIVE,
                url = "https://docs.google.com/document/d/$id/export?format=txt",
                name = "Google Doc ${id.take(8)}",
            )
        }

        if (host == "www.dropbox.com" || host == "dropbox.com" || host == "dl.dropboxusercontent.com") {
            val direct = parsed.newBuilder()
                .host("dl.dropboxusercontent.com")
                .removeAllQueryParameters("dl")
                .addQueryParameter("dl", "1")
                .build()
            val last = parsed.pathSegments.lastOrNull { it.isNotBlank() } ?: "Dropbox file"
            val decoded = runCatching { URLDecoder.decode(last, "UTF-8") }.getOrDefault(last)
            return ResolvedSource(
                source = MemorySourceType.DROPBOX,
                url = direct.toString(),
                name = decoded,
            )
        }

        throw MemorySourceException(
            "unsupported_host",
            "Only Google Drive, Google Docs and Dropbox links are supported.",
        )
    }

    private fun isAllowedDownloadHost(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase()
        if (host in DOWNLOAD_HOSTS) return true
        return DOWNLOAD_HOST_SUFFIXES.any { suffix -> host == suffix || host.endsWith(".$suffix") }
    }

    suspend fun readMemoryDocument(raw: String): FetchedMemoryDocument = withContext(Dispatchers.IO) {
        val resolved = resolveMemoryLink(raw)
        val request = Request.Builder()
            .url(resolved.url)
            .header("Accept", "text/plain, text/markdown, text/html;q=0.8, */*;q=0.5")
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (_: Exception) {
            throw MemorySourceException(
                "source_unreachable",
                "The link did not answer. Check that sharing is set to \"anyone with the link\".",
            )
        }

        response.use { res ->
            if (!res.isSuccessful) {
                throw MemorySourceException(
                    "source_unreachable",
                    "The link answered ${res.code}. Check that sharing is set to \"anyone with the link\".",
                )
            }

            if (!isAllowedDownloadHost(res.request.url.toString())) {
                throw MemorySourceException(
                    "source_unreachable",
                    "That link redirected somewhere OmniVault does not download from.",
                )
            }

            val contentLength = res.header("Content-Length")?.toLongOrNull() ?: 0L
            if (contentLength > MAX_SOURCE_BYTES) {
                throw MemorySourceException("source_too_large", "That file is larger than 512 KB.")
            }

            val bodyStream = res.body?.byteStream()
                ?: throw MemorySourceException("source_empty", "That page had no readable text.")

            val buffer = ByteArray(8192)
            val collected = java.io.ByteArrayOutputStream()
            var total = 0
            while (total < MAX_SOURCE_BYTES) {
                val read = bodyStream.read(buffer, 0, minOf(buffer.size, MAX_SOURCE_BYTES - total))
                if (read <= 0) break
                collected.write(buffer, 0, read)
                total += read
            }

            val rawBody = collected.toString(Charsets.UTF_8.name())
            val contentType = (res.header("Content-Type") ?: "").lowercase()
            val looksLikeHtml = contentType.contains("html") ||
                Regex("^\\s*<(!doctype|html)", RegexOption.IGNORE_CASE).containsMatchIn(rawBody)
            val text = (if (looksLikeHtml) htmlToText(rawBody) else rawBody)
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .trim()

            if (Regex("virus scan warning|too large to scan", RegexOption.IGNORE_CASE).containsMatchIn(text)) {
                throw MemorySourceException(
                    "source_too_large",
                    "Google will not download that file directly. Turn it into a Google Doc, then copy that link.",
                )
            }

            if (text.length < 20) {
                throw MemorySourceException(
                    "source_empty",
                    "That page had no readable text. A Google Doc or a plain text file works best.",
                )
            }

            val fileName = fileNameFrom(res.header("Content-Disposition")) ?: resolved.name

            FetchedMemoryDocument(
                source = resolved.source,
                name = fileName.take(120),
                sourceUrl = resolved.url,
                text = text.take(MAX_MEMORY_CHARS),
            )
        }
    }

    private fun fileNameFrom(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val match = Regex("""filename\*?=(?:UTF-8'')?"?([^";]+)"?""", RegexOption.IGNORE_CASE)
            .find(disposition) ?: return null
        val raw = match.groupValues[1]
        return runCatching { URLDecoder.decode(raw, "UTF-8") }
            .getOrDefault(raw)
            .replace("\"", "")
            .replace("'", "")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    fun htmlToText(html: String): String {
        val stripped = html
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|div|li|h[1-6]|tr|section|article)>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")

        return decodeEntities(stripped)
            .replace(Regex("[ \\t\\x0B\\f]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun decodeEntities(value: String): String =
        Regex("&(#x?[0-9a-f]+|[a-z]+);", RegexOption.IGNORE_CASE).replace(value) { match ->
            val entity = match.groupValues[1].lowercase()
            if (entity.startsWith("#")) {
                val code = if (entity.startsWith("#x")) {
                    entity.drop(2).toIntOrNull(16)
                } else {
                    entity.drop(1).toIntOrNull(10)
                }
                if (code != null && code in 0..0x10FFFF) {
                    String(Character.toChars(code))
                } else {
                    match.value
                }
            } else {
                ENTITIES[entity] ?: match.value
            }
        }
}
