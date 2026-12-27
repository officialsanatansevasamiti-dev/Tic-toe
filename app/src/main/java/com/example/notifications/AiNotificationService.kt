package com.example.notifications

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "AiNotificationService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private const val PREFS_NAME = "dg_ai_notif_history"
private const val KEY_RECENT_TITLES = "recent_titles"
private const val KEY_RECENT_STYLES = "recent_styles"
private const val KEY_TOTAL_GENERATED = "total_generated"
private const val MAX_HISTORY = 18
private const val MAX_SAVED_IMAGES = 12

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

private val ART_STYLES = listOf(
    "royal_gold_palace" to "opulent golden marble palace arena with glowing cyan X and crimson O pieces",
    "neon_cyberpunk_rain" to "rain-slicked futuristic neon cyberpunk rooftop Tic Tac Toe hologram glowing purple and cyan",
    "deep_galaxy_nebula" to "shimmering cosmic galaxy nebula with floating crystalline Tic Tac Toe grid and gold stardust",
    "ice_crystal_citadel" to "translucent arctic ice crystal fortress with aurora lights and frosted glowing game symbols",
    "emerald_jungle_ruins" to "sunlit ancient emerald temple ruins with luminous moss and carved golden Tic Tac Toe board",
    "lava_obsidian_forge" to "volcanic obsidian chamber with molten amber cracks and glowing electric blue vs fiery red symbols",
    "holo_glass_future" to "ultra-clean frosted glassmorphism floating arena in twilight sky with holographic light beams",
    "sunset_desert_mirage" to "golden hour desert dunes with floating jeweled Tic Tac Toe monument and warm lanterns",
    "samurai_crimson_moon" to "dramatic crimson full moon over stylized dojo courtyard with glowing ink-brush X and O marks",
    "arctic_aurora_arena" to "starry polar night beneath swirling green-violet northern lights reflecting off a mirror board",
    "steampunk_brass_clock" to "intricate brass clockwork gears and glowing sapphire vacuum tubes framing a golden grid",
    "cosmic_ocean_trench" to "bioluminescent deep-sea pearl cathedral with floating glowing corals and luminous game board"
)

enum class AiAlertKind {
    DAILY_REMINDER,
    RANK_DROP,
    RANK_CLIMB,
    FRIEND_PLAYING,
    FRIEND_INVITE
}

data class AiAlertContent(
    val title: String,
    val body: String,
    val imagePrompt: String,
    val styleTag: String
)

data class AiAlertBundle(
    val content: AiAlertContent,
    val bitmap: Bitmap?,
    val savedImagePath: String?,
    val imageError: String? = null
)

class AiNotificationService {

    private val alertSchema: Schema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy short push notification title, max 46 chars, fresh phrasing"),
            "body" to Schema.string(description = "Engaging, playful Hinglish or English invite message, max 130 chars, never robotic"),
            "imagePrompt" to Schema.string(description = "Vivid English visual prompt for a 16:9 widescreen game artwork banner, no text or letters in image")
        )
    )

    private val systemInstructions = content {
        text(
            """
            You write fresh, exciting, non-repetitive push notifications for the mobile game DG Tic Tac Toe Royale (by DG Developers).
            Tone: energetic, friendly, competitive, short — mix natural Hinglish and crisp English phrases (like "Aao khelein!", "Rank bachao!", "Crown calling!").
            Rules:
            1. Never repeat any title or message listed under recent history.
            2. Keep title <= 46 characters and body <= 130 characters.
            3. Make imagePrompt purely visual (no text, no words, no letters inside the artwork) depicting a dramatic, premium Tic Tac Toe Royale game scene matching the requested art style.
            4. Never be pushy or spammy — sound like an exciting royal gaming companion.
            """.trimIndent()
        )
    }

    private fun buildTextConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = alertSchema
        maxOutputTokens = 2048
        temperature = 1.0f
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildTextConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstructions
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructions
        )
    }

    private val imageModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runTextWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryTextModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary notification text model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary notification text model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackTextModel) }
    }

    suspend fun generateUniqueAlert(
        context: Context,
        kind: AiAlertKind,
        username: String = "Champion",
        extraContext: String = "",
        generateImage: Boolean = true
    ): Result<AiAlertBundle> = withContext(Dispatchers.IO) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val recentTitles = readHistoryList(prefs, KEY_RECENT_TITLES)
        val recentStyles = readHistoryList(prefs, KEY_RECENT_STYLES)
        val seqNum = prefs.getInt(KEY_TOTAL_GENERATED, 0) + 1

        val availableStyles = ART_STYLES.filter { it.first !in recentStyles.takeLast(6) }
            .ifEmpty { ART_STYLES }
        val (styleTag, styleDesc) = availableStyles.random()

        val situationDesc = when (kind) {
            AiAlertKind.DAILY_REMINDER -> "Invite $username back for a quick fun match of Classic 3x3, 4x4, or Ultimate 9x9. $extraContext"
            AiAlertKind.RANK_DROP -> "URGENT friendly rivalry alert! $username dropped in the Rewards Leaderboard. Context: $extraContext. Tell them to climb back above their rival!"
            AiAlertKind.RANK_CLIMB -> "Celebrate $username climbing up the Rewards Leaderboard! Context: $extraContext"
            AiAlertKind.FRIEND_PLAYING -> "A real friend is online playing live right now! Context: $extraContext. Invite $username to challenge them!"
            AiAlertKind.FRIEND_INVITE -> "A friend just sent a live match invitation! Context: $extraContext"
        }

        val prompt = """
            Alert type: ${kind.name}
            Unique edition number: #$seqNum
            Situation: $situationDesc
            Art direction for imagePrompt: $styleDesc
            Previously used titles (DO NOT repeat or closely paraphrase):
            ${recentTitles.takeLast(10).joinToString(" | ").ifBlank { "none yet" }}
            Return strictly valid JSON matching the schema.
        """.trimIndent()

        val alertContent = try {
            val rawJson = runTextWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Gemini returned an empty notification response."))
            }
            val obj = JSONObject(rawJson)
            AiAlertContent(
                title = obj.optString("title").trim().take(52).ifBlank { "DG Royale Arena Awaits!" },
                body = obj.optString("body").trim().take(150).ifBlank { "Aao khelein $username — claim your crown today!" },
                imagePrompt = obj.optString("imagePrompt").trim().ifBlank { styleDesc } +
                    ", ultra-crisp 3D digital game illustration, vibrant lighting, zero text, zero letters, zero logos",
                styleTag = styleTag
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Notification text generation timed out", e)
            return@withContext Result.failure(Exception("AI message generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Notification text generation failed", e)
            return@withContext Result.failure(Exception(e.localizedMessage ?: "AI message generation failed."))
        }

        // Persist non-repeat history immediately for this unique alert
        appendHistory(prefs, KEY_RECENT_TITLES, alertContent.title)
        appendHistory(prefs, KEY_RECENT_STYLES, styleTag)
        prefs.edit().putInt(KEY_TOTAL_GENERATED, seqNum).apply()

        var generatedBitmap: Bitmap? = null
        var savedPath: String? = null
        var imgError: String? = null

        if (generateImage) {
            try {
                generatedBitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                    val response = imageModel.generateContent(alertContent.imagePrompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts
                        ?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                        ?.image
                }
                if (generatedBitmap != null) {
                    savedPath = saveBitmapToAppDir(context.applicationContext, generatedBitmap)
                } else {
                    imgError = "No image returned by Gemini image model."
                }
            } catch (e: TimeoutCancellationException) {
                imgError = "AI image generation timed out after 60s."
                Log.w(TAG, imgError, e)
            } catch (e: QuotaExceededException) {
                imgError = "AI image quota reached (requires Firebase Blaze plan / available quota)."
                Log.w(TAG, imgError, e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                imgError = e.localizedMessage ?: "AI image generation failed."
                Log.e(TAG, "AI notification image generation failed", e)
            }
        }

        Result.success(
            AiAlertBundle(
                content = alertContent,
                bitmap = generatedBitmap,
                savedImagePath = savedPath,
                imageError = imgError
            )
        )
    }

    private fun saveBitmapToAppDir(context: Context, bitmap: Bitmap): String? {
        return try {
            val dir = File(context.filesDir, "ai_notif_images")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "alert_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            // Prune old images beyond MAX_SAVED_IMAGES
            val all = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
            all.drop(MAX_SAVED_IMAGES).forEach { it.delete() }
            file.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Could not save AI notification bitmap", e)
            null
        }
    }

    private fun readHistoryList(prefs: android.content.SharedPreferences, key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun appendHistory(prefs: android.content.SharedPreferences, key: String, value: String) {
        val updated = (readHistoryList(prefs, key) + value).takeLast(MAX_HISTORY)
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }
}
