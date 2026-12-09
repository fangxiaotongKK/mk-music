package com.mk.music.data.local

import android.content.Context
import com.mk.music.data.model.PersistedStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class MkStorage(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val storeFile: File
        get() = File(context.filesDir, "mk_music_store_v1.json")

    suspend fun load(): PersistedStore = withContext(Dispatchers.IO) {
        if (!storeFile.exists()) return@withContext PersistedStore()
        runCatching {
            json.decodeFromString<PersistedStore>(storeFile.readText(Charsets.UTF_8))
        }.getOrElse { PersistedStore() }
    }

    suspend fun save(store: PersistedStore) = withContext(Dispatchers.IO) {
        saveNow(store)
    }

    fun saveNow(store: PersistedStore) {
        runCatching {
            val tmp = File(context.filesDir, "mk_music_store_v1.tmp")
            tmp.writeText(json.encodeToString(store), Charsets.UTF_8)
            tmp.renameTo(storeFile)
        }
    }

    fun serializeBackup(store: PersistedStore): String = json.encodeToString(store)

    fun parseBackup(raw: String): PersistedStore? = runCatching {
        json.decodeFromString<PersistedStore>(raw)
    }.getOrNull()

    fun getAudioCacheDir(): File {
        return File(context.cacheDir, "mk_audio_cache").apply { mkdirs() }
    }

    fun getAudioCacheSizeMb(): Double {
        val dir = getAudioCacheDir()
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return bytes / (1024.0 * 1024.0)
    }

    fun clearAudioCache() {
        getAudioCacheDir().walkTopDown().filter { it.isFile }.forEach { it.delete() }
    }
}
