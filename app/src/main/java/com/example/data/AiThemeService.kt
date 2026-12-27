package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiThemeService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val UNSAFE_TOKEN_REGEX = Regex("(<script|javascript:|onerror=|onload=|expression\\(|url\\(|@import)", RegexOption.IGNORE_CASE)
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedThemeDraft(
    val name: String,
    val description: String,
    val prompt: String,
    val config: ThemeConfig
)

class AiThemeService {

    private val themeResponseSchema: Schema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short poetic theme title, 2 to 4 words"),
            "description" to Schema.string(description = "Brief 1-sentence visual mood description under 120 characters"),
            "bgTopHex" to Schema.string(description = "Top background hex color like #070915"),
            "bgBottomHex" to Schema.string(description = "Bottom background hex color like #1A0A2E"),
            "surfaceHex" to Schema.string(description = "Card surface hex color like #131730"),
            "boardBgHex" to Schema.string(description = "Game board background hex color like #0C1024"),
            "gridLineHex" to Schema.string(description = "Tic Tac Toe grid line hex color"),
            "primaryHex" to Schema.string(description = "Primary accent hex color"),
            "secondaryHex" to Schema.string(description = "Secondary accent hex color"),
            "xHex" to Schema.string(description = "Player X symbol color hex with strong contrast against boardBgHex"),
            "oHex" to Schema.string(description = "Player O symbol color hex distinct from xHex with strong contrast"),
            "textHex" to Schema.string(description = "Readable foreground text hex color contrasting with bgTopHex and surfaceHex"),
            "winLineHex" to Schema.string(description = "Glowing winning line highlight hex color"),
            "symbolStyle" to Schema.enumeration(ThemeConfig.SYMBOL_STYLES.toList(), "Style of X and O rendering"),
            "boardStyle" to Schema.enumeration(ThemeConfig.BOARD_STYLES.toList(), "Style of the Tic Tac Toe board container"),
            "buttonStyle" to Schema.enumeration(ThemeConfig.BUTTON_STYLES.toList(), "Button appearance style"),
            "cardStyle" to Schema.enumeration(ThemeConfig.CARD_STYLES.toList(), "Card surface style"),
            "glowIntensity" to Schema.integer(description = "Glow intensity integer from 0 to 100"),
            "fontStyle" to Schema.enumeration(ThemeConfig.FONT_STYLES.toList(), "Typography feel"),
            "animationStyle" to Schema.enumeration(ThemeConfig.ANIMATION_STYLES.toList(), "Symbol placement motion"),
            "soundProfile" to Schema.enumeration(ThemeConfig.SOUND_PROFILES.toList(), "Game audio synth feel"),
            "backgroundEffect" to Schema.enumeration(ThemeConfig.BG_EFFECTS.toList(), "Subtle animated arena backdrop effect"),
            "winEffect" to Schema.enumeration(ThemeConfig.WIN_EFFECTS.toList(), "Victory celebration particle effect")
        )
    )

    private val systemInstructions = content {
        text(
            """
            You are the lead visual designer for DG Tic Tac Toe Royale.
            Convert natural-language theme prompts into cohesive, high-contrast, playable game theme JSON configurations.
            Rules:
            1. Every color field MUST be an exact 6-digit hex code starting with '#' (e.g. #0A0B14).
            2. Never return CSS, HTML, scripts, URLs, or extra fields.
            3. Ensure strong contrast between textHex and surfaceHex/bgTopHex, and between xHex/oHex and boardBgHex.
            4. Keep name concise (max 4 words) and description concise (max 140 chars).
            5. Choose distinct, visually striking colors for X and O so players never confuse them.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = themeResponseSchema
        maxOutputTokens = 4096
        temperature = 0.85f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstructions
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructions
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateTheme(
        prompt: String,
        baseTheme: SavedTheme? = null,
        onProgress: (Int) -> Unit = {}
    ): Result<GeneratedThemeDraft> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.length < 4) {
            return Result.failure(IllegalArgumentException("Please describe your theme in a few words."))
        }
        if (cleanPrompt.length > 380) {
            return Result.failure(IllegalArgumentException("Prompt must be 380 characters or fewer."))
        }
        if (UNSAFE_TOKEN_REGEX.containsMatchIn(cleanPrompt)) {
            return Result.failure(IllegalArgumentException("Prompt contains unsupported code or script tokens."))
        }

        val fullPrompt = if (baseTheme != null) {
            """
            Modify this existing theme according to the user's edit request.
            Existing theme name: ${baseTheme.name}
            Existing config JSON: ${JSONObject(baseTheme.config.toMap())}
            Edit instruction: $cleanPrompt
            """.trimIndent()
        } else {
            "Create a stunning custom Tic Tac Toe Royale theme for: $cleanPrompt"
        }

        return try {
            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onProgress(buffer.length)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response. Please try again."))
            }
            if (UNSAFE_TOKEN_REGEX.containsMatchIn(rawJson)) {
                return Result.failure(SecurityException("Generated theme rejected because it contained unsafe tokens."))
            }

            val draft = parseAndValidateTheme(rawJson, cleanPrompt)
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Theme generation timed out", e)
            Result.failure(Exception("Theme generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Theme generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate theme with Gemini."))
        }
    }

    private fun parseAndValidateTheme(rawJson: String, prompt: String): GeneratedThemeDraft {
        val obj = JSONObject(rawJson)
        val rawName = obj.optString("name", "Custom Theme").trim()
        val rawDesc = obj.optString("description", "Custom Gemini theme.").trim()
        val safeName = rawName.replace(Regex("[^a-zA-Z0-9\\s\\-&']"), "").trim().take(48)
            .ifBlank { "AI Custom Theme" }
        val safeDesc = rawDesc.replace(Regex("[<>]"), "").trim().take(200)
            .ifBlank { "Generated by Gemini AI Theme Studio." }

        val d = ThemeConfig()
        val cfg = ThemeConfig(
            bgTopHex = ThemeConfig.sanitizeHex(obj.optString("bgTopHex"), d.bgTopHex),
            bgBottomHex = ThemeConfig.sanitizeHex(obj.optString("bgBottomHex"), d.bgBottomHex),
            surfaceHex = ThemeConfig.sanitizeHex(obj.optString("surfaceHex"), d.surfaceHex),
            boardBgHex = ThemeConfig.sanitizeHex(obj.optString("boardBgHex"), d.boardBgHex),
            gridLineHex = ThemeConfig.sanitizeHex(obj.optString("gridLineHex"), d.gridLineHex),
            primaryHex = ThemeConfig.sanitizeHex(obj.optString("primaryHex"), d.primaryHex),
            secondaryHex = ThemeConfig.sanitizeHex(obj.optString("secondaryHex"), d.secondaryHex),
            xHex = ThemeConfig.sanitizeHex(obj.optString("xHex"), d.xHex),
            oHex = ThemeConfig.sanitizeHex(obj.optString("oHex"), d.oHex),
            textHex = ThemeConfig.sanitizeHex(obj.optString("textHex"), d.textHex),
            winLineHex = ThemeConfig.sanitizeHex(obj.optString("winLineHex"), d.winLineHex),
            symbolStyle = obj.optString("symbolStyle").lowercase().takeIf { it in ThemeConfig.SYMBOL_STYLES } ?: d.symbolStyle,
            boardStyle = obj.optString("boardStyle").lowercase().takeIf { it in ThemeConfig.BOARD_STYLES } ?: d.boardStyle,
            buttonStyle = obj.optString("buttonStyle").lowercase().takeIf { it in ThemeConfig.BUTTON_STYLES } ?: d.buttonStyle,
            cardStyle = obj.optString("cardStyle").lowercase().takeIf { it in ThemeConfig.CARD_STYLES } ?: d.cardStyle,
            glowIntensity = obj.optInt("glowIntensity", d.glowIntensity).coerceIn(0, 100),
            fontStyle = obj.optString("fontStyle").lowercase().takeIf { it in ThemeConfig.FONT_STYLES } ?: d.fontStyle,
            animationStyle = obj.optString("animationStyle").lowercase().takeIf { it in ThemeConfig.ANIMATION_STYLES } ?: d.animationStyle,
            soundProfile = obj.optString("soundProfile").lowercase().takeIf { it in ThemeConfig.SOUND_PROFILES } ?: d.soundProfile,
            backgroundEffect = obj.optString("backgroundEffect").lowercase().takeIf { it in ThemeConfig.BG_EFFECTS } ?: d.backgroundEffect,
            winEffect = obj.optString("winEffect").lowercase().takeIf { it in ThemeConfig.WIN_EFFECTS } ?: d.winEffect
        )
        return GeneratedThemeDraft(
            name = safeName,
            description = safeDesc,
            prompt = prompt,
            config = cfg
        )
    }
}
