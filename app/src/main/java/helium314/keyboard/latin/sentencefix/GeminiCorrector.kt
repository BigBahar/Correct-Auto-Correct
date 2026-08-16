// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.sentencefix

import helium314.keyboard.latin.utils.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional, opt-in bridge to Google's Gemini API for whole-sentence / paragraph correction.
 *
 * This is the ONLY part of the keyboard that uses the network, and it only runs when the user has
 * pasted an API key and explicitly triggers the "Fix sentence" action. Word-level autocorrect and
 * everything else stays fully offline.
 *
 * The prompt is tuned for mixed Hebrew + English text and explicitly instructs the model NOT to
 * censor profanity, matching the app's "your words, your choice" stance. Safety thresholds are set
 * to BLOCK_NONE for the same reason.
 *
 * All methods here block on network I/O and must be called off the main thread.
 */
object GeminiCorrector {
    private const val TAG = "GeminiCorrector"
    const val DEFAULT_MODEL = "gemini-2.0-flash"
    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent"

    /** Result of a correction attempt. Exactly one of [correctedText] / [error] is non-null. */
    data class Result(val correctedText: String?, val error: String?)

    fun correct(apiKey: String, text: String, model: String = DEFAULT_MODEL): Result {
        if (apiKey.isBlank()) return Result(null, "no_key")
        if (text.isBlank()) return Result(null, "empty")
        val usedModel = model.ifBlank { DEFAULT_MODEL }
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(String.format(ENDPOINT, usedModel) + "?key=" + apiKey)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15000
                readTimeout = 25000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            conn.outputStream.use { it.write(buildRequestBody(text, strict = true).toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            var response = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (code == 400) {
                // some keys/projects reject BLOCK_NONE safety settings - retry without them
                conn.disconnect()
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 15000
                    readTimeout = 25000
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(buildRequestBody(text, strict = false).toByteArray(Charsets.UTF_8)) }
                val retryCode = conn.responseCode
                val retryStream = if (retryCode in 200..299) conn.inputStream else conn.errorStream
                response = retryStream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
                if (retryCode !in 200..299) {
                    Log.w(TAG, "Gemini retry HTTP $retryCode: ${response.take(300)}")
                    return Result(null, "http_$retryCode")
                }
            } else if (code !in 200..299) {
                Log.w(TAG, "Gemini HTTP $code: ${response.take(300)}")
                return Result(null, "http_$code")
            }
            val corrected = parseResponse(response)
            if (corrected.isNullOrBlank()) Result(null, "parse") else Result(corrected.trim(), null)
        } catch (e: Exception) {
            Log.w(TAG, "Gemini request failed", e)
            Result(null, e.message ?: "exception")
        } finally {
            conn?.disconnect()
        }
    }

    private fun buildPrompt(text: String): String =
        "You are a bilingual (Hebrew and English) writing corrector for a mobile keyboard. " +
        "Fix spelling, grammar, punctuation, spacing and obvious typos in the user's text below. " +
        "Keep each part in its original language (Hebrew stays Hebrew, English stays English) and keep " +
        "right-to-left and left-to-right text intact. Preserve the original meaning, tone, casing style, " +
        "emojis and line breaks. Make the smallest changes needed - do not rewrite or add content. " +
        "Do NOT censor, remove, mask or soften profanity, slang or swear words - keep them exactly as intended. " +
        "Return ONLY the corrected text, with no quotes, labels or explanations.\n\n" +
        "Text:\n" + text

    /** [strict] adds BLOCK_NONE safety settings, which some keys/projects reject with a 400. */
    private fun buildRequestBody(text: String, strict: Boolean): String {
        val part = JSONObject().put("text", buildPrompt(text))
        val content = JSONObject().put("parts", JSONArray().put(part))
        val body = JSONObject()
            .put("contents", JSONArray().put(content))
            .put("generationConfig", JSONObject().put("temperature", 0.2))
        if (strict) {
            val safety = JSONArray()
            listOf(
                "HARM_CATEGORY_HARASSMENT",
                "HARM_CATEGORY_HATE_SPEECH",
                "HARM_CATEGORY_SEXUALLY_EXPLICIT",
                "HARM_CATEGORY_DANGEROUS_CONTENT",
            ).forEach {
                safety.put(JSONObject().put("category", it).put("threshold", "BLOCK_NONE"))
            }
            body.put("safetySettings", safety)
        }
        return body.toString()
    }

    private fun parseResponse(response: String): String? = try {
        val candidates = JSONObject(response).optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) null
        else {
            val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
            if (parts == null) null
            else buildString { for (i in 0 until parts.length()) append(parts.getJSONObject(i).optString("text", "")) }
        }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to parse Gemini response", e)
        null
    }
}
