package com.magium.rust

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
 * High-speed, name-preserving, gender-aware translator with permanent disk caching
 * and predictive background prefetching.
 *
 * - Native game files (en, fr) bypass translation completely (0ms offline).
 * - Protects character & lore proper nouns (e.g. "Rose", "Flower", "Barry", "Daren", "Kate")
 *   using gender-matched stand-in tokens so verbs and pronouns conjugate accurately across
 *   all 18 translated languages, then restores each name wrapped cleanly in "" (e.g. "Rose").
 */
class MagiumTranslator(private val filesDir: File) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val caches = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()
    private val dirtyLangs = ConcurrentHashMap.newKeySet<String>()
    private val lastPersistMs = ConcurrentHashMap<String, Long>()
    private val persistIntervalMs = 15_000L

    private data class NameToken(
        val original: String,
        val standIn: String,
        val code: String,
    )

    // Longest multi-word names first so "Cutthroat Dave" matches before "Dave"
    private val protectedNames = listOf(
        // Multi-word names
        NameToken("Cutthroat Dave", "Victor901", "901"),
        NameToken("Billy Bob", "Thomas902", "902"),
        NameToken("Golden Fox", "Amina903", "903"),
        // Female characters (unambiguous feminine stand-ins -> correct feminine verbs/pronouns!)
        NameToken("Rose", "Sarah910", "910"),
        NameToken("Flower", "Clara911", "911"),
        NameToken("Kate", "Nadia912", "912"),
        NameToken("Leila", "Hannah913", "913"),
        NameToken("Melindra", "Julia914", "914"),
        NameToken("Illuna", "Elena915", "915"),
        NameToken("Arraka", "Sofia916", "916"),
        NameToken("Diane", "Lina917", "917"),
        NameToken("Meridith", "Maya918", "918"),
        NameToken("Eleya", "Salma919", "919"),
        NameToken("Ella", "Hana920", "920"),
        // Male characters (unambiguous masculine stand-ins -> correct masculine verbs/pronouns!)
        NameToken("Barry", "David930", "930"),
        NameToken("Daren", "Daniel931", "931"),
        NameToken("Hadrik", "Marcus932", "932"),
        NameToken("Eiden", "Lucas933", "933"),
        NameToken("Tyrath", "Samuel934", "934"),
        NameToken("Selkram", "Arthur935", "935"),
        NameToken("Ulruk", "Simon936", "936"),
        NameToken("Memphir", "Adam937", "937"),
        NameToken("Azarius", "Robert938", "938"),
        NameToken("Talmak", "James939", "939"),
        NameToken("Fyron", "Kevin940", "940"),
        NameToken("Golmyck", "Paul941", "941"),
        NameToken("Kelrim", "Carl942", "942"),
        NameToken("Gontrok", "Mark943", "943"),
        NameToken("Velgos", "Eric944", "944"),
        NameToken("Wilhelm", "Alex945", "945"),
        NameToken("Nolderan", "Luke946", "946"),
        NameToken("Albert", "John947", "947"),
        NameToken("Bruce", "Peter948", "948"),
        NameToken("Leo", "Omar949", "949"),
        NameToken("Henry", "Tariq950", "950"),
        NameToken("Zack", "Ryan951", "951"),
        // Key world lore & proper places
        NameToken("Magium", "Mag960", "960"),
        NameToken("Varathia", "Var961", "961"),
        NameToken("Lessathi", "Les962", "962"),
        NameToken("lessathi", "Les962", "962"),
        NameToken("Stillwater", "Stl963", "963"),
        NameToken("stillwater", "Stl963", "963"),
        NameToken("Thilias", "Thi964", "964"),
        NameToken("Ollendor", "Oll965", "965"),
        NameToken("Galamir", "Gal966", "966"),
        NameToken("Banshee", "Ban967", "967"),
        NameToken("Heksol", "Hek968", "968"),
    )

    private val protectRegexes: List<Pair<Regex, String>> = protectedNames.map { tok ->
        Regex("\\b${Regex.escape(tok.original)}\\b") to tok.standIn
    }

    // Stand-in codes whose Arabic transliteration naturally starts with one of the Arabic
    // clitic letters (و/ل/ب/ف/ك), so we don't mistakenly treat their first letter as a preposition.
    private val arabicStandInOwnStarts: Map<String, Set<Char>> = mapOf(
        "901" to setOf('ف'), // فيكتور (Victor)
        "911" to setOf('ك'), // كلارا (Clara)
        "917" to setOf('ل'), // لينا (Lina)
        "933" to setOf('ل'), // لوكاس (Lucas)
        "940" to setOf('ك'), // كيفن (Kevin)
        "941" to setOf('ب'), // بول (Paul)
        "942" to setOf('ك'), // كارل (Carl)
        "946" to setOf('ل'), // لوك (Luke)
        "948" to setOf('ب'), // بيتر (Peter)
    )

    private data class RestoreRule(
        val regex: Regex,
        val original: String,
        val code: String,
    )

    private val restoreRules: List<RestoreRule> = protectedNames
        .distinctBy { it.code }
        .map { tok ->
            // Captures any optional attached prefix + stand-in word before the unique 3-digit code
            RestoreRule(
                regex = Regex("([^\\s\"'.,!?:;()\\[\\]،؛。、「」『』]*?)[\\s\\-_]?${tok.code}"),
                original = tok.original,
                code = tok.code,
            )
        }

    // Catches any remaining quoted English/Latin proper nouns in Arabic/Urdu not yet BiDi-isolated
    private val unisolatedQuotedLatinRegex = Regex("(?<!\\u2066)\"([A-Za-z][A-Za-z0-9'\\- ]{1,32})\"(?!\\u2069)")

    private fun isRtlLang(lang: String): Boolean = lang == "ar" || lang == "ur"

    fun needsTranslation(locale: String): Boolean = locale != "en" && locale != "fr"

    private fun apiLangCode(locale: String): String = when (locale) {
        "zh" -> "zh-CN"
        else -> locale
    }

    private fun protectNames(text: String): String {
        var s = text
        for ((regex, standIn) in protectRegexes) {
            if (s.contains(regex)) {
                s = regex.replace(s, standIn)
            }
        }
        return s
    }

    /**
     * Restores protected character/lore names surrounded in "".
     *
     * For RTL languages (Arabic, Urdu):
     * 1. Preserves attached Arabic clitic prepositions (و، ل، ب، ف، ك) before the restored name
     *    (e.g. "لدافيد 930" -> "لـ ⁦\"Barry\"⁩", "وSara910" -> "و⁦\"Rose\"⁩").
     * 2. Wraps every English name in Unicode Left-to-Right Isolate (\u2066...\u2069) so quotes
     *    stay glued to the name and the name NEVER jumps to the beginning or end of an Arabic line.
     * 3. Prepends a Right-to-Left Mark (\u200F) so sentences starting with an English name still
     *    maintain strict RTL paragraph flow everywhere in the UI.
     */
    private fun restoreNames(translated: String, lang: String): String {
        val rtl = isRtlLang(lang)
        var s = translated
        for (rule in restoreRules) {
            if (rule.regex.containsMatchIn(s)) {
                s = rule.regex.replace(s) { match ->
                    val word = match.groupValues[1]
                    var prefix = ""
                    if (rtl && word.isNotEmpty()) {
                        val first = word[0]
                        val isClitic = first == 'و' || first == 'ل' || first == 'ب' || first == 'ف' || first == 'ك'
                        if (isClitic && word.length >= 2) {
                            val second = word[1]
                            val attachedToLatin = second in 'A'..'Z' || second in 'a'..'z'
                            val ownStarts = arabicStandInOwnStarts[rule.code].orEmpty()
                            val attachedToArabicStandIn = word.length >= 4 && (
                                first !in ownStarts ||
                                    ((first == 'و' || first == 'ل' || first == 'ب') && second in ownStarts)
                                )
                            if (attachedToLatin || attachedToArabicStandIn) {
                                prefix = if (first == 'ل' || first == 'ب' || first == 'ك') {
                                    "${first}ـ "
                                } else {
                                    first.toString()
                                }
                            }
                        }
                    }
                    if (rtl) {
                        "$prefix\u2066\"${rule.original}\"\u2069"
                    } else {
                        "\"${rule.original}\""
                    }
                }
            }
        }

        if (rtl) {
            // Isolate any remaining quoted English names/words too
            s = unisolatedQuotedLatinRegex.replace(s) { m ->
                "\u2066\"${m.groupValues[1]}\"\u2069"
            }
            if (s.isNotBlank() && !s.startsWith('\u200F')) {
                s = "\u200F$s"
            }
        }
        return s
    }

    private fun cacheFor(lang: String): ConcurrentHashMap<String, String> {
        return caches.getOrPut(lang) {
            val map = ConcurrentHashMap<String, String>()
            // Bump cache version to v3 so Arabic/Urdu strings refresh with BiDi isolation & preposition fix
            val file = File(filesDir, "translations_v3_$lang.json")
            if (file.exists()) {
                runCatching {
                    val decoded = json.decodeFromString<Map<String, String>>(file.readText())
                    map.putAll(decoded)
                }
            }
            map
        }
    }

    private fun persistCacheIfDue(lang: String, force: Boolean = false) {
        if (!force && !dirtyLangs.contains(lang)) return
        val now = System.currentTimeMillis()
        val prev = lastPersistMs[lang] ?: 0L
        if (!force && now - prev < persistIntervalMs) return
        val map = caches[lang] ?: return
        dirtyLangs.remove(lang)
        lastPersistMs[lang] = now
        runCatching {
            val file = File(filesDir, "translations_v3_$lang.json")
            val tmp = File(filesDir, "translations_v3_$lang.json.tmp")
            tmp.writeText(json.encodeToString(HashMap(map)))
            tmp.renameTo(file)
        }
    }

    /** Flush any pending translation cache writes (called cleanly on app background / ON_STOP). */
    fun flushCaches() {
        for (lang in dirtyLangs.toList()) {
            persistCacheIfDue(lang, force = true)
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

    suspend fun prefetchTexts(texts: List<String>, lang: String) {
        if (!needsTranslation(lang) || texts.isEmpty()) return
        translateBatch(texts, lang)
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
                } else if (text.isNotBlank()) {
                    missing.add(text)
                }
            }

            if (missing.isEmpty()) return@withContext result

            // Pack into fast ~3600-char batches and execute all batches IN PARALLEL!
            val chunks = ArrayList<List<String>>()
            var currentChunk = ArrayList<String>()
            var currentLen = 0
            for (s in missing) {
                if (currentChunk.isNotEmpty() && currentLen + s.length > 3600) {
                    chunks.add(currentChunk)
                    currentChunk = ArrayList()
                    currentLen = 0
                }
                currentChunk.add(s)
                currentLen += s.length + 14
            }
            if (currentChunk.isNotEmpty()) chunks.add(currentChunk)

            val apiLang = apiLangCode(lang)
            val sep = "\n§§§999§§§\n"

            val chunkResults = coroutineScope {
                chunks.map { chunk ->
                    async(Dispatchers.IO) {
                        val pairs = ArrayList<Pair<String, String>>(chunk.size)
                        if (chunk.size == 1) {
                            val protected = protectNames(chunk[0])
                            val single = fetchTranslation(protected, apiLang)?.let { restoreNames(it, lang) }
                            if (single != null) pairs.add(chunk[0] to single)
                        } else {
                            val protectedItems = chunk.map { protectNames(it) }
                            val joined = protectedItems.joinToString(sep)
                            val translatedJoined = fetchTranslation(joined, apiLang)
                            val splitParts = translatedJoined
                                ?.split(Regex("\\s*§§§\\s*999\\s*§§§\\s*"))
                                ?.map { restoreNames(it.trim(), lang) }

                            if (splitParts != null && splitParts.size == chunk.size) {
                                for (i in chunk.indices) {
                                    if (splitParts[i].isNotEmpty()) {
                                        pairs.add(chunk[i] to splitParts[i])
                                    }
                                }
                            } else {
                                // Parallel per-item fallback if delimiter count mismatched
                                val itemPairs = chunk.mapIndexed { idx, orig ->
                                    async(Dispatchers.IO) {
                                        fetchTranslation(protectedItems[idx], apiLang)
                                            ?.let { orig to restoreNames(it, lang) }
                                    }
                                }.awaitAll().filterNotNull()
                                pairs.addAll(itemPairs)
                            }
                        }
                        pairs
                    }
                }.awaitAll()
            }

            var dirty = false
            for (batch in chunkResults) {
                for ((orig, tr) in batch) {
                    cache[orig] = tr
                    result[orig] = tr
                    dirty = true
                }
            }

            if (dirty) {
                dirtyLangs.add(lang)
                persistCacheIfDue(lang, force = false)
            }
            result
        }

    private fun fetchTranslation(text: String, targetLang: String): String? {
        return runCatching {
            val url = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=$targetLang&dt=t")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 7000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Connection", "keep-alive")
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
