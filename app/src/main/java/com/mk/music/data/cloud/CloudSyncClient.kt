package com.mk.music.data.cloud

import android.content.Context
import com.mk.music.data.model.InstalledPlugin
import com.mk.music.data.model.PersistedStore
import com.mk.music.data.model.RadioStation
import com.mk.music.data.model.Track
import com.mk.music.data.model.TrackSourceType
import com.mk.music.data.model.UserPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class CloudAccountInfo(
    val userId: String,
    val email: String,
    val displayName: String,
    val lastSyncedAtMs: Long = 0L
)

@Serializable
private data class StoredCloudSession(
    val userId: String,
    val email: String,
    val displayName: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val lastSyncedAtMs: Long = 0L
)

@Serializable
private data class CloudSyncPayload(
    val favoriteIds: List<String> = emptyList(),
    val favoriteRadioIds: List<String> = emptyList(),
    val historyIds: List<String> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val cachedTracks: List<Track> = emptyList(),
    val plugins: List<InstalledPlugin> = emptyList(),
    val customRadios: List<RadioStation> = emptyList(),
    val activeOnlinePluginId: String? = null
)

data class CloudAuthResult(
    val ok: Boolean,
    val account: CloudAccountInfo? = null,
    val error: String? = null
)

data class CloudSyncStats(
    val favs: Int = 0,
    val playlists: Int = 0,
    val plugins: Int = 0,
    val radios: Int = 0
)

data class CloudInspectResult(
    val ok: Boolean,
    val hasCloudData: Boolean = false,
    val hasLocalData: Boolean = false,
    val cloudStats: CloudSyncStats = CloudSyncStats(),
    val localStats: CloudSyncStats = CloudSyncStats(),
    val error: String? = null
)

data class CloudSyncResult(
    val ok: Boolean,
    val action: String? = null, // "pushed" | "pulled" | "merged"
    val store: PersistedStore? = null,
    val account: CloudAccountInfo? = null,
    val error: String? = null
)

class CloudSyncClient(private val context: Context) {

    companion object {
        private const val SUPABASE_URL = "https://xixmetnnxdayxbfyncyk.supabase.co"
        private const val SUPABASE_KEY = "sb_publishable_dY2eLdX38Q57Snyx9tFZ8A_fOIH8_8-"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val sessionFile: File
        get() = File(context.filesDir, "mk_cloud_session_v1.json")

    private fun loadSession(): StoredCloudSession? {
        if (!sessionFile.exists()) return null
        return runCatching {
            json.decodeFromString<StoredCloudSession>(sessionFile.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    private fun saveSession(session: StoredCloudSession?) {
        runCatching {
            if (session == null) {
                if (sessionFile.exists()) sessionFile.delete()
                return
            }
            val tmp = File(context.filesDir, "mk_cloud_session_v1.tmp")
            tmp.writeText(json.encodeToString(session), Charsets.UTF_8)
            tmp.renameTo(sessionFile)
        }
    }

    private fun StoredCloudSession.toPublic() = CloudAccountInfo(
        userId = userId,
        email = email,
        displayName = displayName,
        lastSyncedAtMs = lastSyncedAtMs
    )

    fun getAccount(): CloudAccountInfo? = loadSession()?.toPublic()

    fun signOut() {
        saveSession(null)
    }

    private fun normalizeEmail(raw: String): String {
        val trimmed = raw.trim().lowercase()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("@")) return trimmed
        val safe = trimmed.replace(Regex("[^a-z0-9._-]"), "")
        return if (safe.isNotEmpty()) "$safe@mk.music" else ""
    }

    private fun displayNameFromEmail(email: String): String {
        return if (email.endsWith("@mk.music")) email.removeSuffix("@mk.music") else email
    }

    private fun translateError(raw: String): String {
        val low = raw.lowercase()
        return when {
            "invalid login credentials" in low -> "账号或密码错误"
            "user already registered" in low || "already been registered" in low -> "该账号已注册，请直接登录"
            "password should be at least" in low -> "密码至少需要 6 位"
            "unable to validate email" in low || "invalid format" in low -> "账号格式不正确（请输入字母数字用户名或邮箱）"
            "rate limit" in low || "too many requests" in low -> "操作过于频繁，请稍后再试"
            "email not confirmed" in low -> "该邮箱尚未验证"
            else -> raw.ifBlank { "请求失败，请检查网络" }
        }
    }

    suspend fun signUp(account: String, password: String): CloudAuthResult = withContext(Dispatchers.IO) {
        val email = normalizeEmail(account)
        if (email.isEmpty()) return@withContext CloudAuthResult(false, error = "请输入用户名（字母/数字）或邮箱")
        if (password.length < 6) return@withContext CloudAuthResult(false, error = "密码至少需要 6 位")

        runCatching {
            val bodyJson = JSONObject().put("email", email).put("password", password).toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/signup")
                .header("apikey", SUPABASE_KEY)
                .header("Content-Type", "application/json")
                .post(bodyJson.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val access = obj?.optString("access_token").orEmpty()
                val refresh = obj?.optString("refresh_token").orEmpty()
                val userId = obj?.optJSONObject("user")?.optString("id").orEmpty()
                if (!resp.isSuccessful || access.isBlank() || userId.isBlank()) {
                    val msg = obj?.optString("msg").orEmpty()
                        .ifBlank { obj?.optString("error_description").orEmpty() }
                        .ifBlank { obj?.optString("message").orEmpty() }
                        .ifBlank { "注册失败 (${resp.code})" }
                    return@withContext CloudAuthResult(false, error = translateError(msg))
                }
                val expiresIn = obj?.optLong("expires_in", 3600L) ?: 3600L
                val session = StoredCloudSession(
                    userId = userId,
                    email = email,
                    displayName = displayNameFromEmail(email),
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                    lastSyncedAtMs = 0L
                )
                saveSession(session)
                CloudAuthResult(true, account = session.toPublic())
            }
        }.getOrElse {
            CloudAuthResult(false, error = "无法连接云端服务，请检查网络")
        }
    }

    suspend fun signIn(account: String, password: String): CloudAuthResult = withContext(Dispatchers.IO) {
        val email = normalizeEmail(account)
        if (email.isEmpty()) return@withContext CloudAuthResult(false, error = "请输入用户名或邮箱")
        if (password.isEmpty()) return@withContext CloudAuthResult(false, error = "请输入密码")

        runCatching {
            val bodyJson = JSONObject().put("email", email).put("password", password).toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=password")
                .header("apikey", SUPABASE_KEY)
                .header("Content-Type", "application/json")
                .post(bodyJson.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val access = obj?.optString("access_token").orEmpty()
                val refresh = obj?.optString("refresh_token").orEmpty()
                val userId = obj?.optJSONObject("user")?.optString("id").orEmpty()
                if (!resp.isSuccessful || access.isBlank() || userId.isBlank()) {
                    val msg = obj?.optString("msg").orEmpty()
                        .ifBlank { obj?.optString("error_description").orEmpty() }
                        .ifBlank { obj?.optString("message").orEmpty() }
                        .ifBlank { "登录失败 (${resp.code})" }
                    return@withContext CloudAuthResult(false, error = translateError(msg))
                }
                val expiresIn = obj?.optLong("expires_in", 3600L) ?: 3600L
                val session = StoredCloudSession(
                    userId = userId,
                    email = email,
                    displayName = displayNameFromEmail(email),
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                    lastSyncedAtMs = 0L
                )
                saveSession(session)
                CloudAuthResult(true, account = session.toPublic())
            }
        }.getOrElse {
            CloudAuthResult(false, error = "无法连接云端服务，请检查网络")
        }
    }

    private fun ensureFreshSession(): StoredCloudSession? {
        val cur = loadSession() ?: return null
        if (System.currentTimeMillis() < cur.expiresAtMs - 120_000L) return cur
        return runCatching {
            val bodyJson = JSONObject().put("refresh_token", cur.refreshToken).toString()
            val req = Request.Builder()
                .url("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token")
                .header("apikey", SUPABASE_KEY)
                .header("Content-Type", "application/json")
                .post(bodyJson.toRequestBody(JSON_MEDIA))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val access = obj?.optString("access_token").orEmpty()
                val refresh = obj?.optString("refresh_token").orEmpty()
                if (resp.isSuccessful && access.isNotBlank() && refresh.isNotBlank()) {
                    val expiresIn = obj?.optLong("expires_in", 3600L) ?: 3600L
                    val updated = cur.copy(
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L
                    )
                    saveSession(updated)
                    updated
                } else if (resp.code == 400 || resp.code == 401) {
                    saveSession(null)
                    null
                } else {
                    cur
                }
            }
        }.getOrElse { cur }
    }

    private fun buildPayload(store: PersistedStore): CloudSyncPayload {
        val neededIds = LinkedHashSet<String>(store.favoriteIds)
        neededIds.addAll(store.historyIds.take(200))
        store.playlists.forEach { pl -> neededIds.addAll(pl.trackIds) }
        val essential = mutableListOf<Track>()
        val extras = mutableListOf<Track>()
        for (t in store.cachedTracks) {
            if (t.sourceType == TrackSourceType.LOCAL) continue
            if (t.id in neededIds) essential.add(t)
            else if (extras.size < 150) extras.add(t)
        }
        return CloudSyncPayload(
            favoriteIds = store.favoriteIds,
            favoriteRadioIds = store.favoriteRadioIds,
            historyIds = store.historyIds.take(200),
            playlists = store.playlists,
            cachedTracks = essential + extras,
            plugins = store.plugins,
            customRadios = store.customRadios,
            activeOnlinePluginId = store.settings.activeOnlinePluginId
        )
    }

    private fun pushPayload(session: StoredCloudSession, store: PersistedStore): Long {
        val now = System.currentTimeMillis()
        val payloadStr = json.encodeToString(buildPayload(store))
        val bodyStr = JSONObject()
            .put("user_id", session.userId)
            .put("payload", JSONObject(payloadStr))
            .put("updated_at", now)
            .toString()

        val req = Request.Builder()
            .url("$SUPABASE_URL/rest/v1/user_sync_data?on_conflict=user_id")
            .header("apikey", SUPABASE_KEY)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Content-Type", "application/json")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(bodyStr.toRequestBody(JSON_MEDIA))
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("同步上传失败 (${resp.code})")
            }
        }
        saveSession(session.copy(lastSyncedAtMs = now))
        return now
    }

    private fun unionMerge(
        local: PersistedStore,
        cloud: CloudSyncPayload,
        dedupePlugins: (List<InstalledPlugin>) -> List<InstalledPlugin>
    ): PersistedStore {
        val favs = (cloud.favoriteIds + local.favoriteIds).distinct()
        val favRadios = (cloud.favoriteRadioIds + local.favoriteRadioIds).distinct()
        val history = (cloud.historyIds + local.historyIds).distinct().take(200)
        val tracks = (cloud.cachedTracks + local.cachedTracks).distinctBy { it.id }

        val plMap = LinkedHashMap<String, UserPlaylist>()
        local.playlists.forEach { plMap[it.id] = it }
        cloud.playlists.forEach { cp ->
            val existing = plMap[cp.id]
            if (existing != null) {
                plMap[cp.id] = existing.copy(
                    name = cp.name.ifBlank { existing.name },
                    trackIds = (cp.trackIds + existing.trackIds).distinct()
                )
            } else {
                plMap[cp.id] = cp
            }
        }

        val plugins = dedupePlugins(cloud.plugins + local.plugins)
        val radios = (cloud.customRadios + local.customRadios).distinctBy { it.streamUrl.trim().lowercase() }
        val activeId = local.settings.activeOnlinePluginId
            ?: cloud.activeOnlinePluginId
            ?: plugins.firstOrNull { it.enabled }?.id

        return local.copy(
            settings = local.settings.copy(activeOnlinePluginId = activeId),
            favoriteIds = favs,
            favoriteRadioIds = favRadios,
            historyIds = history,
            cachedTracks = tracks,
            playlists = plMap.values.toList(),
            plugins = plugins,
            customRadios = radios
        )
    }

    private fun applyCloudSnapshot(local: PersistedStore, cloud: CloudSyncPayload): PersistedStore {
        val tracks = (cloud.cachedTracks + local.cachedTracks).distinctBy { it.id }
        val activeId = cloud.activeOnlinePluginId
            ?: local.settings.activeOnlinePluginId
            ?: cloud.plugins.firstOrNull { it.enabled }?.id

        return local.copy(
            settings = local.settings.copy(activeOnlinePluginId = activeId),
            favoriteIds = cloud.favoriteIds,
            favoriteRadioIds = cloud.favoriteRadioIds,
            historyIds = cloud.historyIds.take(200),
            cachedTracks = tracks,
            playlists = cloud.playlists,
            plugins = cloud.plugins,
            customRadios = cloud.customRadios
        )
    }

    suspend fun inspectConflict(currentStore: PersistedStore): CloudInspectResult = withContext(Dispatchers.IO) {
        val localStats = CloudSyncStats(
            favs = currentStore.favoriteIds.size,
            playlists = currentStore.playlists.size,
            plugins = currentStore.plugins.size,
            radios = currentStore.customRadios.size + currentStore.favoriteRadioIds.size
        )
        val hasLocalData = localStats.favs > 0 || localStats.playlists > 0 || localStats.plugins > 0 || localStats.radios > 0
        val session = ensureFreshSession()
            ?: return@withContext CloudInspectResult(false, hasLocalData = hasLocalData, localStats = localStats, error = "未登录")

        runCatching {
            val uid = URLEncoder.encode(session.userId, "UTF-8")
            val req = Request.Builder()
                .url("$SUPABASE_URL/rest/v1/user_sync_data?user_id=eq.$uid&select=payload,updated_at")
                .header("apikey", SUPABASE_KEY)
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()
            val row: JSONObject? = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("检查云端失败 (${resp.code})")
                val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull()
                if (arr != null && arr.length() > 0) arr.optJSONObject(0) else null
            }
            val payloadObj = row?.optJSONObject("payload")
            if (payloadObj == null || payloadObj.length() == 0) {
                return@withContext CloudInspectResult(
                    ok = true,
                    hasCloudData = false,
                    hasLocalData = hasLocalData,
                    localStats = localStats
                )
            }
            val cloudPayload = json.decodeFromString<CloudSyncPayload>(payloadObj.toString())
            val cloudStats = CloudSyncStats(
                favs = cloudPayload.favoriteIds.size,
                playlists = cloudPayload.playlists.size,
                plugins = cloudPayload.plugins.size,
                radios = cloudPayload.customRadios.size + cloudPayload.favoriteRadioIds.size
            )
            val hasCloudData = cloudStats.favs > 0 || cloudStats.playlists > 0 || cloudStats.plugins > 0 || cloudStats.radios > 0
            CloudInspectResult(
                ok = true,
                hasCloudData = hasCloudData,
                hasLocalData = hasLocalData,
                cloudStats = cloudStats,
                localStats = localStats
            )
        }.getOrElse { e ->
            CloudInspectResult(false, hasLocalData = hasLocalData, localStats = localStats, error = e.message)
        }
    }

    suspend fun syncStore(
        currentStore: PersistedStore,
        mode: String = "auto", // "auto" | "push" | "merge" | "pull" | "overwrite"
        dedupePlugins: (List<InstalledPlugin>) -> List<InstalledPlugin>
    ): CloudSyncResult = withContext(Dispatchers.IO) {
        val session = ensureFreshSession()
            ?: return@withContext CloudSyncResult(false, account = null, error = "未登录或登录已过期")

        runCatching {
            if (mode == "push") {
                pushPayload(session, currentStore)
                return@withContext CloudSyncResult(true, action = "pushed", store = currentStore, account = getAccount())
            }

            val uid = URLEncoder.encode(session.userId, "UTF-8")

            // Ultra-lightweight `pull` mode: checks ONLY `updated_at` (~30 bytes), fetches payload ONLY if newer!
            if (mode == "pull") {
                val checkReq = Request.Builder()
                    .url("$SUPABASE_URL/rest/v1/user_sync_data?user_id=eq.$uid&select=updated_at")
                    .header("apikey", SUPABASE_KEY)
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .get()
                    .build()
                val cloudTs: Long = http.newCall(checkReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext CloudSyncResult(false, account = getAccount())
                    val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull()
                    if (arr != null && arr.length() > 0) arr.optJSONObject(0)?.optLong("updated_at", 0L) ?: 0L else 0L
                }
                if (cloudTs <= session.lastSyncedAtMs) {
                    return@withContext CloudSyncResult(true, action = "noop", account = getAccount())
                }
            }

            val req = Request.Builder()
                .url("$SUPABASE_URL/rest/v1/user_sync_data?user_id=eq.$uid&select=payload,updated_at")
                .header("apikey", SUPABASE_KEY)
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()

            val row: JSONObject? = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("拉取云端数据失败 (${resp.code})")
                val arr = runCatching { JSONArray(resp.body?.string().orEmpty()) }.getOrNull()
                if (arr != null && arr.length() > 0) arr.optJSONObject(0) else null
            }

            val payloadObj = row?.optJSONObject("payload")
            if (row == null || payloadObj == null || payloadObj.length() == 0) {
                pushPayload(session, currentStore)
                return@withContext CloudSyncResult(true, action = "pushed", store = currentStore, account = getAccount())
            }

            val cloudUpdatedAt = row.optLong("updated_at", 0L)
            val cloudPayload = json.decodeFromString<CloudSyncPayload>(payloadObj.toString())

            if (mode == "overwrite") {
                val overwritten = applyCloudSnapshot(currentStore, cloudPayload)
                saveSession(session.copy(lastSyncedAtMs = if (cloudUpdatedAt > 0L) cloudUpdatedAt else System.currentTimeMillis()))
                return@withContext CloudSyncResult(true, action = "pulled", store = overwritten, account = getAccount())
            }

            if (mode == "merge" || session.lastSyncedAtMs == 0L) {
                val merged = unionMerge(currentStore, cloudPayload, dedupePlugins)
                pushPayload(session, merged)
                return@withContext CloudSyncResult(true, action = "merged", store = merged, account = getAccount())
            }

            if (cloudUpdatedAt > session.lastSyncedAtMs) {
                val pulled = applyCloudSnapshot(currentStore, cloudPayload)
                saveSession(session.copy(lastSyncedAtMs = cloudUpdatedAt))
                return@withContext CloudSyncResult(true, action = "pulled", store = pulled, account = getAccount())
            }

            pushPayload(session, currentStore)
            CloudSyncResult(true, action = "pushed", store = currentStore, account = getAccount())
        }.getOrElse { e ->
            CloudSyncResult(false, account = getAccount(), error = e.message ?: "云同步失败，请稍后重试")
        }
    }
}
