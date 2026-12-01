package io.pureg.launcher.feature.updater

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Interpreta respostas JSON da API de Releases do GitHub e seleciona o APK oficial assinado da PureG Launcher.
 */
object GitHubReleaseParser {
    private val sha256Regex = Regex("\\b([a-fA-F0-9]{64})\\b")

    fun parseLatestRelease(jsonText: String): GitHubReleaseInfo? {
        return runCatching {
            parseReleaseObject(JSONObject(jsonText))
        }.getOrNull()
    }

    fun parseReleasesList(jsonArrayText: String): GitHubReleaseInfo? {
        return runCatching {
            val array = JSONArray(jsonArrayText)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) continue
                val parsed = parseReleaseObject(obj)
                if (parsed != null) return@runCatching parsed
            }
            null
        }.getOrNull()
    }

    fun parseReleaseObject(root: JSONObject): GitHubReleaseInfo? {
        val tagName = root.optString("tag_name").trim()
        if (tagName.isEmpty()) return null

        val releaseName = root.optString("name").trim().ifEmpty { tagName }
        val publishedAt = root.optString("published_at").trim()
        val notes = root.optString("body").orEmpty()
        val assetsArray = root.optJSONArray("assets") ?: return null

        val compatibleAssets = ArrayList<GitHubReleaseAsset>()
        for (i in 0 until assetsArray.length()) {
            val item = assetsArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val lowerName = name.lowercase(Locale.ROOT)
            if (!lowerName.endsWith(".apk")) continue
            if ("debloat" in lowerName || "unsigned" in lowerName) continue

            val apiUrl = item.optString("url").trim().ifEmpty {
                item.optString("browser_download_url").trim()
            }
            if (!apiUrl.startsWith("https://")) continue

            compatibleAssets.add(
                GitHubReleaseAsset(
                    name = name,
                    apiUrl = apiUrl,
                    sizeBytes = item.optLong("size", 0L),
                    contentType = item.optString("content_type", "application/vnd.android.package-archive"),
                    expectedSha256 = extractSha256ForAsset(notes, name),
                ),
            )
        }

        val apkAsset = compatibleAssets.firstOrNull {
            val lower = it.name.lowercase(Locale.ROOT)
            "standard" in lower && "-debug" !in lower
        }
            ?: compatibleAssets.firstOrNull { "-debug" !in it.name.lowercase(Locale.ROOT) }
            ?: compatibleAssets.firstOrNull()
            ?: return null
        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            publishedAt = publishedAt,
            notes = notes,
            apkAsset = apkAsset,
        )
    }

    fun extractSha256ForAsset(body: String, assetName: String): String? {
        if (body.isBlank() || assetName.isBlank()) return null
        val targetLower = assetName.lowercase(Locale.ROOT)
        for (line in body.lineSequence()) {
            val lowerLine = line.lowercase(Locale.ROOT)
            if (targetLower !in lowerLine) continue
            val match = sha256Regex.find(line)
            if (match != null) {
                return match.groupValues[1].lowercase(Locale.ROOT)
            }
        }
        return null
    }
}
