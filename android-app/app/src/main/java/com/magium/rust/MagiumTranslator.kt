package com.magium.rust

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight on-device cached translator for languages without native chapter files (ar, es, de).
 * Every translated paragraph/choice is persisted permanently in filesDir/translations_cache_<lang>.json
 * so revisited scenes work 100% offline. Falls back cleanly to original text when offline.
 */
class MagiumTranslator(private val filesDir: File) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val caches = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()

    fun needsTranslation(locale: String): Boolean = locale in setOf("ar", "es", "de")

    private fun cacheFor(lang: String): ConcurrentHashMap<String, String> {
        return caches.getOrPut(lang) {
            val map = ConcurrentHashMap<String, String>()
            val file = File(filesDir, "translations_cache_$lang.json")
            if (file.exists()) {
                runCatching {
                    val decoded = json.decodeFromString<Map<String, String>>(file.readText())
                    map.putAll(decoded)
                }
            }
            map
        }
    }

    private fun persistCache(lang: String, map: Map<String, String>) {
        runCatching {
            val file = File(filesDir, "translations_cache_$lang.json")
            val tmp = File(filesDir, "translations_cache_$lang.json.tmp")
            tmp.writeText(json.encodeToString(map))
            tmp.renameTo(file)
        }
    }

    suspend fun translateScene(scene: SceneViewDto, lang: String): SceneViewDto =
        withContext(Dispatchers.IO) {
            if (!needsTranslation(lang)) return@withContext scene

            val allStrings = LinkedHashSet<String>()
            scene.paragraphs.forEach { if (it.isNotBlank()) allStrings.add(it) }
            scene.choices.forEach { if (it.text.isNotBlank()) allStrings.add(it.text) }
            scene.unlockedAchievements.forEach { if (it.caption.isNotBlank()) allStrings.add(it.caption) }

            val translated = translateBatch(allStrings.toList(), lang)
            scene.copy(
                paragraphs = scene.paragraphs.map { translated[it] ?: it },
                choices = scene.choices.map { ch -> ch.copy(text = translated[ch.text] ?: ch.text) },
                unlockedAchievements = scene.unlockedAchievements.map { ach ->
                    ach.copy(caption = translated[ach.caption] ?: ach.caption)
                },
            )
        }

    suspend fun translateBookAchievements(
        book: BookAchievementsDto,
        lang: String,
    ): BookAchievementsDto = withContext(Dispatchers.IO) {
        if (!needsTranslation(lang)) return@withContext book

        val allStrings = LinkedHashSet<String>()
        book.chapters.forEach { ch ->
            ch.items.forEach { item ->
                if (item.title.isNotBlank()) allStrings.add(item.title)
                if (item.caption.isNotBlank()) allStrings.add(item.caption)
            }
        }
        val translated = translateBatch(allStrings.toList(), lang)
        book.copy(
            chapters = book.chapters.map { ch ->
                ch.copy(
                    items = ch.items.map { item ->
                        item.copy(
                            title = translated[item.title] ?: item.title,
                            caption = translated[item.caption] ?: item.caption,
                        )
                    },
                )
            },
        )
    }

    suspend fun translateBatch(inputs: List<String>, lang: String): Map<String, String> =
        withContext(Dispatchers.IO) {
            val cache = cacheFor(lang)
            val result = HashMap<String, String>(inputs.size)
            val missing = ArrayList<String>()

            for (text in inputs) {
                val cached = cache[text]
                if (cached != null) {
                    result[text] = cached
                } else {
                    missing.add(text)
                }
            }

            if (missing.isEmpty()) return@withContext result

            var dirty = false
            // Group into ~2800-char batches separated by a numeric sentinel token unlikely to be mangled
            val chunks = ArrayList<List<String>>()
            var currentChunk = ArrayList<String>()
            var currentLen = 0
            for (s in missing) {
                if (currentChunk.isNotEmpty() && currentLen + s.length > 2600) {
                    chunks.add(currentChunk)
                    currentChunk = ArrayList()
                    currentLen = 0
                }
                currentChunk.add(s)
                currentLen += s.length + 16
            }
            if (currentChunk.isNotEmpty()) chunks.add(currentChunk)

            val sep = "\n§§§999§§§\n"
            for (chunk in chunks) {
                if (chunk.size == 1) {
                    val single = fetchTranslation(chunk[0], lang)
                    if (single != null) {
                        cache[chunk[0]] = single
                        result[chunk[0]] = single
                        dirty = true
                    }
                    continue
                }

                val joined = chunk.joinToString(sep)
                val translatedJoined = fetchTranslation(joined, lang)
                val splitParts = translatedJoined
                    ?.split(Regex("\\s*§§§\\s*999\\s*§§§\\s*"))
                    ?.map { it.trim() }

                if (splitParts != null && splitParts.size == chunk.size) {
                    for (i in chunk.indices) {
                        val tr = splitParts[i]
                        if (tr.isNotEmpty()) {
                            cache[chunk[i]] = tr
                            result[chunk[i]] = tr
                            dirty = true
                        }
                    }
                } else {
                    // Safe per-item fallback if separator count differed
                    for (item in chunk) {
                        val tr = fetchTranslation(item, lang)
                        if (tr != null) {
                            cache[item] = tr
                            result[item] = tr
                            dirty = true
                        }
                    }
                }
            }

            if (dirty) {
                persistCache(lang, HashMap(cache))
            }
            result
        }

    private fun fetchTranslation(text: String, targetLang: String): String? {
        return runCatching {
            val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=$targetLang&dt=t")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            val body = "q=" + URLEncoder.encode(text, "UTF-8")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()

            val root = json.parseToJsonElement(raw).jsonArray
            val segments = root.firstOrNull()?.jsonArray ?: return@runCatching null
            buildString {
                for (seg in segments) {
                    if (seg is JsonArray && seg.isNotEmpty()) {
                        append(seg[0].jsonPrimitive.content)
                    }
                }
            }.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
