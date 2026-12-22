package com.example.mobilemathstudio.ocr

/** One GitHub release asset that can update the offline OCR model. */
data class GithubOcrAsset(
    val tagName: String,
    val zipName: String,
    val downloadUrl: String,
    val sha256: String?,
)

/**
 * Reads the fields the updater needs from a GitHub Releases API payload.
 * Kept free of Android APIs so unit tests can feed a saved JSON sample.
 */
object GithubOcrRelease {
    fun parse(json: String): GithubOcrAsset {
        val tag = stringField(json, "tag_name")
            ?: error("GitHub release has no tag_name")
        val assets = assetsArray(json)
        val zip = assets.firstOrNull { asset ->
            val name = stringField(asset, "name").orEmpty()
            name.startsWith("mobile_math_ocr") && name.endsWith(".zip")
        } ?: error("GitHub release has no mobile_math_ocr zip")
        val url = stringField(zip, "browser_download_url")
            ?: error("GitHub asset has no download URL")
        val digest = stringField(zip, "digest")
        val sha = digest
            ?.substringAfter("sha256:", missingDelimiterValue = "")
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
        return GithubOcrAsset(
            tagName = tag,
            zipName = stringField(zip, "name").orEmpty(),
            downloadUrl = url,
            sha256 = sha,
        )
    }

    fun displayVersion(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        return if (trimmed.startsWith("v", ignoreCase = true)) {
            "v" + trimmed.drop(1)
        } else {
            "v$trimmed"
        }
    }

    /** Negative when [local] is older than [remote]. */
    fun compareVersions(local: String, remote: String): Int {
        val left = versionParts(local)
        val right = versionParts(remote)
        val n = maxOf(left.size, right.size)
        for (i in 0 until n) {
            val a = left.getOrElse(i) { 0 }
            val b = right.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    fun expectedSha256(asset: GithubOcrAsset): String? {
        asset.sha256?.let { return it }
        return if (displayVersion(asset.tagName) == "v1") {
            OcrModelManager.EXPECTED_SHA256
        } else {
            null
        }
    }

    private fun versionParts(raw: String): List<Int> {
        val body = raw.trim().removePrefix("v").removePrefix("V")
        if (body.isEmpty()) return listOf(0)
        return body.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    private fun stringField(json: String, key: String): String? {
        val pattern = Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""")
        val match = pattern.find(json) ?: return null
        return match.groupValues[1]
            .replace("\\/", "/")
            .replace("\\\"", "\"")
    }

    private fun assetsArray(json: String): List<String> {
        val key = json.indexOf("\"assets\"")
        if (key < 0) return emptyList()
        val start = json.indexOf('[', key)
        if (start < 0) return emptyList()
        val objects = mutableListOf<String>()
        var depth = 0
        var objectStart = -1
        var i = start + 1
        while (i < json.length) {
            when (json[i]) {
                '{' -> {
                    if (depth == 0) objectStart = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && objectStart >= 0) {
                        objects += json.substring(objectStart, i + 1)
                        objectStart = -1
                    }
                }
                ']' -> if (depth == 0) return objects
            }
            i++
        }
        return objects
    }
}
