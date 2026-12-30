package com.example.music

import org.json.JSONArray
import org.json.JSONObject

data class MusicTrack(
    val id: String,
    val title: String,
    val localPath: String,
    val addedAtMs: Long = System.currentTimeMillis(),
) {
    fun toJson(includeLocalPath: Boolean = true): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        if (includeLocalPath) {
            put("localPath", localPath)
        }
        put("addedAtMs", addedAtMs)
    }

    companion object {
        fun fromJson(json: JSONObject): MusicTrack? {
            val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null
            val title = json.optString("title").takeIf { it.isNotBlank() } ?: "Track"
            val path = json.optString("localPath").orEmpty()
            val addedAt = json.optLong("addedAtMs", 0L)
            return MusicTrack(id = id, title = title, localPath = path, addedAtMs = addedAt)
        }
    }
}

data class MusicPlayerSettings(
    val volume: Float = 0.7f,
    val loopEnabled: Boolean = true,
    val tracks: List<MusicTrack> = emptyList(),
    val activeTrackId: String? = null,
) {
    fun clampedVolume(): Float = volume.coerceIn(0f, 1f)

    fun withVolume(nextVolume: Float): MusicPlayerSettings =
        copy(volume = nextVolume.coerceIn(0f, 1f))

    fun stepVolume(delta: Float): MusicPlayerSettings =
        withVolume(((volume + delta) * 100f).toInt() / 100f)

    fun toJson(includeLocalPaths: Boolean = true): JSONObject = JSONObject().apply {
        put("volume", clampedVolume().toDouble())
        put("loopEnabled", loopEnabled)
        put("activeTrackId", activeTrackId ?: JSONObject.NULL)
        put(
            "tracks",
            JSONArray().apply {
                tracks.forEach { put(it.toJson(includeLocalPath = includeLocalPaths)) }
            },
        )
    }

    companion object {
        const val VOLUME_STEP = 0.05f

        fun fromJson(json: JSONObject): MusicPlayerSettings {
            val vol = json.optDouble("volume", 0.7).let {
                if (it.isNaN() || it.isInfinite()) 0.7f else it.toFloat().coerceIn(0f, 1f)
            }
            val loop = json.optBoolean("loopEnabled", true)
            val activeId = json.optString("activeTrackId").takeIf { it.isNotBlank() && it != "null" }
            val arr = json.optJSONArray("tracks")
            val parsedTracks = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        MusicTrack.fromJson(obj)?.let { add(it) }
                    }
                }
            }
            return MusicPlayerSettings(
                volume = vol,
                loopEnabled = loop,
                tracks = parsedTracks,
                activeTrackId = activeId,
            )
        }
    }
}
