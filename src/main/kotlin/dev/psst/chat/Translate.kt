package dev.psst.chat

import com.google.gson.JsonParser
import dev.psst.Psst
import dev.psst.PsstConfig
import net.minecraft.client.Minecraft
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * A message translated into the game's language by DeepL with the user's own API key ([PsstConfig.deeplKey]), on
 * asking only. Kept for the session, by text.
 */
object Translate {
    /** [text] the translation, [from] the language it was in; [error] instead if it failed; all null while asked. */
    class Result(val text: String?, val from: String?, val error: String?)

    private val PENDING = Result(null, null, null)
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build()
    private val results = ConcurrentHashMap<String, Result>()

    /** Bumped when a translation comes back, so what shows them lays out again. */
    @Volatile
    var version = 0
        private set

    fun get(text: String): Result? = results[text]

    /** The game's language's code ("fr"). */
    fun targetCode(): String = Minecraft.getInstance().options.languageCode.substringBefore('_').lowercase()

    /** The game's language as DeepL names its targets: en_us → EN-US, pt_br → PT-BR, zh_tw → ZH-HANT, fr_fr → FR. */
    internal fun target(code: String): String {
        val (lang, region) = code.lowercase().split('_').let { it[0] to it.getOrNull(1) }
        return when (lang) {
            "en" -> if (region == "gb") "EN-GB" else "EN-US"
            "pt" -> if (region == "br") "PT-BR" else "PT-PT"
            "zh" -> if (region == "tw" || region == "hk") "ZH-HANT" else "ZH-HANS"
            else -> lang.uppercase()
        }
    }

    /** Asks for [text] translated, unless it is or is being. */
    fun request(text: String) {
        val now = results[text]
        if (now != null && now.error == null) return
        val key = Psst.config.deeplKey.trim()
        if (key.isEmpty()) {
            done(text, Result(null, null, "set your DeepL API key in the settings (Translation)"))
            return
        }
        results[text] = PENDING
        version++
        val host = if (key.endsWith(":fx")) "api-free.deepl.com" else "api.deepl.com"
        val form = "text=" + URLEncoder.encode(text, StandardCharsets.UTF_8) +
            "&target_lang=" + target(Minecraft.getInstance().options.languageCode)
        val req = HttpRequest.newBuilder(URI.create("https://$host/v2/translate"))
            .timeout(Duration.ofSeconds(10))
            .header("Authorization", "DeepL-Auth-Key $key")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build()
        http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete { res, err ->
            val result = try {
                when {
                    err != null -> Result(null, null, "no connection")
                    res.statusCode() == 403 -> Result(null, null, "DeepL refused the API key")
                    res.statusCode() == 456 -> Result(null, null, "this month's DeepL quota is used up")
                    res.statusCode() == 429 -> Result(null, null, "too many requests, try again in a bit")
                    res.statusCode() != 200 -> Result(null, null, "DeepL error ${res.statusCode()}")
                    else -> parse(res.body())
                }
            } catch (e: Exception) {
                Psst.LOG.debug("Translation failed: {}", e.toString())
                Result(null, null, "unreadable answer")
            }
            done(text, result)
        }
    }

    private fun done(text: String, result: Result) = Minecraft.getInstance().execute {
        results[text] = result
        version++
    }

    /** {"translations":[{"detected_source_language":"FR","text":"…"}]} */
    internal fun parse(body: String): Result {
        val t = JsonParser.parseString(body).asJsonObject.getAsJsonArray("translations")[0].asJsonObject
        return Result(t["text"].asString, t["detected_source_language"]?.asString?.lowercase(), null)
    }
}
