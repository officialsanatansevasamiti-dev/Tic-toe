package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppearanceMode {
    DARK, LIGHT;
    companion object {
        fun fromRaw(raw: String?): AppearanceMode =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class GameMode(val label: String, val shortLabel: String, val boardSize: Int, val cellCount: Int) {
    CLASSIC_3X3("Classic 3×3", "3×3", 3, 9),
    ADVANCED_4X4("Advanced 4×4", "4×4", 4, 16),
    ULTIMATE("Ultimate 9×9", "Ultimate", 9, 81);

    companion object {
        fun fromRaw(raw: String?): GameMode =
            entries.firstOrNull { it.name == raw } ?: CLASSIC_3X3
    }
}

enum class AiDifficulty(val label: String, val subtitle: String, val pointsOnWin: Int) {
    BEGINNER("Beginner", "Learning the basics", 8),
    EASY("Easy", "Casual challenge", 12),
    MEDIUM("Medium", "Blocks & tactics", 18),
    HARD("Hard", "Smart lookahead", 26),
    EXPERT("Expert", "Grandmaster engine", 36);

    companion object {
        fun fromRaw(raw: String?): AiDifficulty =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class PlayType(val label: String) {
    COMPUTER("vs Computer"),
    LOCAL("Local 2P"),
    ONLINE("Online");

    companion object {
        fun fromRaw(raw: String?): PlayType =
            entries.firstOrNull { it.name == raw } ?: COMPUTER
    }
}

enum class MatchResult(val label: String) {
    WIN("Victory"),
    LOSS("Defeat"),
    DRAW("Draw");

    companion object {
        fun fromRaw(raw: String?): MatchResult =
            entries.firstOrNull { it.name == raw } ?: DRAW
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class ThemeConfig(
    val bgTopHex: String = "#090B16",
    val bgBottomHex: String = "#14102E",
    val surfaceHex: String = "#151933",
    val boardBgHex: String = "#0E1226",
    val gridLineHex: String = "#2CE5FF",
    val primaryHex: String = "#00E5FF",
    val secondaryHex: String = "#FF2E93",
    val xHex: String = "#00E5FF",
    val oHex: String = "#FF2E93",
    val textHex: String = "#F3F6FF",
    val winLineHex: String = "#FFC857",
    val symbolStyle: String = "neon",       // neon, royal, hollow, pixel, sharp, double
    val boardStyle: String = "glass",       // glass, solid, outlined, hologram, matrix
    val buttonStyle: String = "pill",       // pill, sharp, outlined, glow
    val cardStyle: String = "glass",        // glass, elevated, bordered, minimal
    val glowIntensity: Int = 75,            // 0..100
    val fontStyle: String = "futuristic",   // futuristic, modern, mono, royal
    val animationStyle: String = "spring",  // spring, snappy, smooth, pulse
    val soundProfile: String = "cyber",     // cyber, royal, crystal, retro, soft, cosmic
    val backgroundEffect: String = "grid",  // grid, stars, aura, matrix, glass, minimal
    val winEffect: String = "burst"         // burst, confetti, shockwave, sparkle, glow
) {
    fun toMap(): Map<String, Any> = mapOf(
        "bgTopHex" to bgTopHex,
        "bgBottomHex" to bgBottomHex,
        "surfaceHex" to surfaceHex,
        "boardBgHex" to boardBgHex,
        "gridLineHex" to gridLineHex,
        "primaryHex" to primaryHex,
        "secondaryHex" to secondaryHex,
        "xHex" to xHex,
        "oHex" to oHex,
        "textHex" to textHex,
        "winLineHex" to winLineHex,
        "symbolStyle" to symbolStyle,
        "boardStyle" to boardStyle,
        "buttonStyle" to buttonStyle,
        "cardStyle" to cardStyle,
        "glowIntensity" to glowIntensity.coerceIn(0, 100),
        "fontStyle" to fontStyle,
        "animationStyle" to animationStyle,
        "soundProfile" to soundProfile,
        "backgroundEffect" to backgroundEffect,
        "winEffect" to winEffect
    )

    companion object {
        private val HEX_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
        val SYMBOL_STYLES = setOf("neon", "royal", "hollow", "pixel", "sharp", "double")
        val BOARD_STYLES = setOf("glass", "solid", "outlined", "hologram", "matrix")
        val BUTTON_STYLES = setOf("pill", "sharp", "outlined", "glow")
        val CARD_STYLES = setOf("glass", "elevated", "bordered", "minimal")
        val FONT_STYLES = setOf("futuristic", "modern", "mono", "royal")
        val ANIMATION_STYLES = setOf("spring", "snappy", "smooth", "pulse")
        val SOUND_PROFILES = setOf("cyber", "royal", "crystal", "retro", "soft", "cosmic")
        val BG_EFFECTS = setOf("grid", "stars", "aura", "matrix", "glass", "minimal")
        val WIN_EFFECTS = setOf("burst", "confetti", "shockwave", "sparkle", "glow")

        fun sanitizeHex(raw: String?, fallback: String): String {
            val cleaned = raw?.trim()?.uppercase().orEmpty()
            return if (HEX_REGEX.matches(cleaned)) cleaned else fallback
        }

        fun fromRawMap(map: Map<String, Any?>?): ThemeConfig {
            if (map == null) return ThemeConfig()
            val d = ThemeConfig()
            return ThemeConfig(
                bgTopHex = sanitizeHex(map["bgTopHex"] as? String, d.bgTopHex),
                bgBottomHex = sanitizeHex(map["bgBottomHex"] as? String, d.bgBottomHex),
                surfaceHex = sanitizeHex(map["surfaceHex"] as? String, d.surfaceHex),
                boardBgHex = sanitizeHex(map["boardBgHex"] as? String, d.boardBgHex),
                gridLineHex = sanitizeHex(map["gridLineHex"] as? String, d.gridLineHex),
                primaryHex = sanitizeHex(map["primaryHex"] as? String, d.primaryHex),
                secondaryHex = sanitizeHex(map["secondaryHex"] as? String, d.secondaryHex),
                xHex = sanitizeHex(map["xHex"] as? String, d.xHex),
                oHex = sanitizeHex(map["oHex"] as? String, d.oHex),
                textHex = sanitizeHex(map["textHex"] as? String, d.textHex),
                winLineHex = sanitizeHex(map["winLineHex"] as? String, d.winLineHex),
                symbolStyle = (map["symbolStyle"] as? String)?.lowercase()?.takeIf { it in SYMBOL_STYLES } ?: d.symbolStyle,
                boardStyle = (map["boardStyle"] as? String)?.lowercase()?.takeIf { it in BOARD_STYLES } ?: d.boardStyle,
                buttonStyle = (map["buttonStyle"] as? String)?.lowercase()?.takeIf { it in BUTTON_STYLES } ?: d.buttonStyle,
                cardStyle = (map["cardStyle"] as? String)?.lowercase()?.takeIf { it in CARD_STYLES } ?: d.cardStyle,
                glowIntensity = ((map["glowIntensity"] as? Number)?.toInt() ?: d.glowIntensity).coerceIn(0, 100),
                fontStyle = (map["fontStyle"] as? String)?.lowercase()?.takeIf { it in FONT_STYLES } ?: d.fontStyle,
                animationStyle = (map["animationStyle"] as? String)?.lowercase()?.takeIf { it in ANIMATION_STYLES } ?: d.animationStyle,
                soundProfile = (map["soundProfile"] as? String)?.lowercase()?.takeIf { it in SOUND_PROFILES } ?: d.soundProfile,
                backgroundEffect = (map["backgroundEffect"] as? String)?.lowercase()?.takeIf { it in BG_EFFECTS } ?: d.backgroundEffect,
                winEffect = (map["winEffect"] as? String)?.lowercase()?.takeIf { it in WIN_EFFECTS } ?: d.winEffect
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SavedTheme(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val prompt: String = "",
    val source: String = "builtin",
    val config: ThemeConfig = ThemeConfig(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedTheme(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val name: String = "",
    val description: String = "",
    val shareCode: String = "",
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val config: ThemeConfig = ThemeConfig(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val appearanceMode: String = "DARK",
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val muteChatByDefault: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val profileVisibility: String = "public",
    val activeThemeId: String = "neon_cyberpunk",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val username: String = "Player",
    val usernameLower: String = "player",
    val playerCode: String = "DG0000",
    val photoUrl: String? = null,
    val totalMatches: Long = 0L,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val winStreak: Long = 0L,
    val points: Long = 0L,
    val level: Long = 1L,
    val favoriteThemeId: String = "neon_cyberpunk",
    val profileVisibility: String = "public",
    val statusState: String = "online",
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val winRatePercent: Int
        get() = if (totalMatches <= 0L) 0 else ((wins * 100.0) / totalMatches).toInt()
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromUsername: String = "",
    val toUsername: String = "",
    val memberUids: List<String> = emptyList(),
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val userA: String = "",
    val userB: String = "",
    val nameA: String = "",
    val nameB: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun friendUidFor(myUid: String): String = if (userA == myUid) userB else userA
    fun friendNameFor(myUid: String): String = if (userA == myUid) nameB else nameA
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val blockedUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val mode: String = "CLASSIC_3X3",
    val hostUid: String = "",
    val guestUid: String? = null,
    val hostName: String = "Host",
    val guestName: String? = null,
    val memberUids: List<String> = emptyList(),
    val visibility: String = "public",
    val status: String = "waiting",
    val board: List<String> = List(9) { "" },
    val macroBoard: List<String>? = null,
    val activeSubBoard: Long? = null,
    val turn: String = "X",
    val winner: String = "",
    val winningLine: List<Long> = emptyList(),
    val moveCount: Long = 0L,
    val lastMoveBy: String? = null,
    val rematchBy: List<String> = emptyList(),
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun mySymbol(uid: String): String = if (hostUid == uid) "X" else "O"
    fun opponentNameFor(uid: String): String =
        if (hostUid == uid) (guestName ?: "Waiting...") else hostName
    fun opponentUidFor(uid: String): String? =
        if (hostUid == uid) guestUid else hostUid
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "text",
    val deliveryStatus: String = "sent",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val opponentName: String = "",
    val opponentUid: String? = null,
    val mode: String = "CLASSIC_3X3",
    val playType: String = "COMPUTER",
    val difficulty: String? = null,
    val result: String = "DRAW",
    val playerSymbol: String = "X",
    val movesCount: Long = 0L,
    val pointsDelta: Long = 0L,
    val roomId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val type: String = "ACCOUNT",
    val title: String = "",
    val body: String = "",
    val roomId: String? = null,
    val roomCode: String? = null,
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * All 15 professionally crafted starting themes requested in the platform spec.
 */
object BuiltInThemes {
    val all: List<SavedTheme> = listOf(
        SavedTheme(
            id = "neon_cyberpunk",
            name = "Neon Cyberpunk",
            description = "Electric cyan & magenta over obsidian grid",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#070915", bgBottomHex = "#1A0A2E", surfaceHex = "#131730",
                boardBgHex = "#0C1024", gridLineHex = "#00E5FF", primaryHex = "#00E5FF",
                secondaryHex = "#FF2E93", xHex = "#00F0FF", oHex = "#FF2E93",
                textHex = "#F4F8FF", winLineHex = "#FFE600", symbolStyle = "neon",
                boardStyle = "glass", buttonStyle = "glow", cardStyle = "glass",
                glowIntensity = 90, fontStyle = "futuristic", animationStyle = "spring",
                soundProfile = "cyber", backgroundEffect = "grid", winEffect = "burst"
            )
        ),
        SavedTheme(
            id = "royal_gold",
            name = "Royal Gold",
            description = "Gilded palace amber & champagne ivory",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#140F06", bgBottomHex = "#291D0A", surfaceHex = "#21180B",
                boardBgHex = "#181107", gridLineHex = "#D4AF37", primaryHex = "#FFC857",
                secondaryHex = "#E5B567", xHex = "#FFD166", oHex = "#F4E4BC",
                textHex = "#FFF8E7", winLineHex = "#FFFFFF", symbolStyle = "royal",
                boardStyle = "outlined", buttonStyle = "pill", cardStyle = "bordered",
                glowIntensity = 70, fontStyle = "royal", animationStyle = "smooth",
                soundProfile = "royal", backgroundEffect = "aura", winEffect = "sparkle"
            )
        ),
        SavedTheme(
            id = "galaxy_universe",
            name = "Galaxy Universe",
            description = "Deep nebula indigo with starlight accents",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#08061A", bgBottomHex = "#1F0D3D", surfaceHex = "#171130",
                boardBgHex = "#0E0A21", gridLineHex = "#7B61FF", primaryHex = "#9D4EDD",
                secondaryHex = "#48CAE4", xHex = "#64DFDF", oHex = "#C77DFF",
                textHex = "#F5F0FF", winLineHex = "#FFD166", symbolStyle = "neon",
                boardStyle = "hologram", buttonStyle = "glow", cardStyle = "glass",
                glowIntensity = 85, fontStyle = "futuristic", animationStyle = "pulse",
                soundProfile = "cosmic", backgroundEffect = "stars", winEffect = "sparkle"
            )
        ),
        SavedTheme(
            id = "midnight_black",
            name = "Midnight Black",
            description = "Stealth monochrome carbon with silver edge",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#050507", bgBottomHex = "#111217", surfaceHex = "#14151B",
                boardBgHex = "#0B0C10", gridLineHex = "#3E4352", primaryHex = "#E5E7EB",
                secondaryHex = "#9CA3AF", xHex = "#FFFFFF", oHex = "#94A3B8",
                textHex = "#F9FAFB", winLineHex = "#38BDF8", symbolStyle = "sharp",
                boardStyle = "solid", buttonStyle = "sharp", cardStyle = "minimal",
                glowIntensity = 35, fontStyle = "modern", animationStyle = "snappy",
                soundProfile = "soft", backgroundEffect = "minimal", winEffect = "glow"
            )
        ),
        SavedTheme(
            id = "electric_blue",
            name = "Electric Blue",
            description = "High-voltage cobalt beams & crisp white",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#051026", bgBottomHex = "#0A2351", surfaceHex = "#0C1E42",
                boardBgHex = "#071530", gridLineHex = "#2979FF", primaryHex = "#00B0FF",
                secondaryHex = "#80D8FF", xHex = "#40C4FF", oHex = "#FFFFFF",
                textHex = "#EDF6FF", winLineHex = "#FFD740", symbolStyle = "double",
                boardStyle = "glass", buttonStyle = "glow", cardStyle = "glass",
                glowIntensity = 88, fontStyle = "futuristic", animationStyle = "snappy",
                soundProfile = "cyber", backgroundEffect = "grid", winEffect = "shockwave"
            )
        ),
        SavedTheme(
            id = "purple_dreams",
            name = "Purple Dreams",
            description = "Velvet amethyst, orchid glow & soft glass",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#140924", bgBottomHex = "#2E124D", surfaceHex = "#23103B",
                boardBgHex = "#180B2B", gridLineHex = "#A855F7", primaryHex = "#C084FC",
                secondaryHex = "#F472B6", xHex = "#E879F9", oHex = "#A78BFA",
                textHex = "#FAF5FF", winLineHex = "#FDE047", symbolStyle = "hollow",
                boardStyle = "glass", buttonStyle = "pill", cardStyle = "glass",
                glowIntensity = 78, fontStyle = "modern", animationStyle = "smooth",
                soundProfile = "crystal", backgroundEffect = "aura", winEffect = "confetti"
            )
        ),
        SavedTheme(
            id = "crimson_fire",
            name = "Crimson Fire",
            description = "Molten ember crimson & volcanic orange",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#170608", bgBottomHex = "#330B0D", surfaceHex = "#240C0F",
                boardBgHex = "#19080A", gridLineHex = "#FF4D4D", primaryHex = "#FF3D5A",
                secondaryHex = "#FF9100", xHex = "#FF4D6D", oHex = "#FFAA00",
                textHex = "#FFF1F2", winLineHex = "#FFE066", symbolStyle = "sharp",
                boardStyle = "outlined", buttonStyle = "glow", cardStyle = "bordered",
                glowIntensity = 85, fontStyle = "futuristic", animationStyle = "snappy",
                soundProfile = "cyber", backgroundEffect = "aura", winEffect = "burst"
            )
        ),
        SavedTheme(
            id = "emerald_forest",
            name = "Emerald Forest",
            description = "Luminous jade canopy & sunlit gold moss",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#061A12", bgBottomHex = "#0E2E22", surfaceHex = "#0E261C",
                boardBgHex = "#091B14", gridLineHex = "#10B981", primaryHex = "#34D399",
                secondaryHex = "#FBBF24", xHex = "#2DD4BF", oHex = "#FDE68A",
                textHex = "#ECFDF5", winLineHex = "#FFFFFF", symbolStyle = "hollow",
                boardStyle = "glass", buttonStyle = "pill", cardStyle = "elevated",
                glowIntensity = 60, fontStyle = "modern", animationStyle = "smooth",
                soundProfile = "soft", backgroundEffect = "stars", winEffect = "sparkle"
            )
        ),
        SavedTheme(
            id = "ice_kingdom",
            name = "Ice Kingdom",
            description = "Arctic glacier blue & crystalline frost",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#0B1B2B", bgBottomHex = "#153652", surfaceHex = "#122B42",
                boardBgHex = "#0C2133", gridLineHex = "#67E8F9", primaryHex = "#A5F3FC",
                secondaryHex = "#38BDF8", xHex = "#E0F2FE", oHex = "#38BDF8",
                textHex = "#F0F9FF", winLineHex = "#FFFFFF", symbolStyle = "double",
                boardStyle = "hologram", buttonStyle = "pill", cardStyle = "glass",
                glowIntensity = 75, fontStyle = "modern", animationStyle = "smooth",
                soundProfile = "crystal", backgroundEffect = "stars", winEffect = "sparkle"
            )
        ),
        SavedTheme(
            id = "matrix_digital",
            name = "Matrix Digital",
            description = "Terminal phosphor green & monospaced grid",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#020A04", bgBottomHex = "#05190A", surfaceHex = "#071F0D",
                boardBgHex = "#031006", gridLineHex = "#00FF41", primaryHex = "#00FF41",
                secondaryHex = "#008F11", xHex = "#00FF41", oHex = "#80FF9E",
                textHex = "#D8FFE0", winLineHex = "#FFFFFF", symbolStyle = "pixel",
                boardStyle = "matrix", buttonStyle = "sharp", cardStyle = "bordered",
                glowIntensity = 80, fontStyle = "mono", animationStyle = "snappy",
                soundProfile = "retro", backgroundEffect = "matrix", winEffect = "shockwave"
            )
        ),
        SavedTheme(
            id = "sunset_glow",
            name = "Sunset Glow",
            description = "Horizon coral, tangerine & twilight plum",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#1E0F29", bgBottomHex = "#4A1C2F", surfaceHex = "#33162D",
                boardBgHex = "#241022", gridLineHex = "#FF7E67", primaryHex = "#FF8C42",
                secondaryHex = "#FF3C78", xHex = "#FFD166", oHex = "#FF5E7E",
                textHex = "#FFF6ED", winLineHex = "#FFFFFF", symbolStyle = "neon",
                boardStyle = "glass", buttonStyle = "pill", cardStyle = "glass",
                glowIntensity = 72, fontStyle = "modern", animationStyle = "spring",
                soundProfile = "soft", backgroundEffect = "aura", winEffect = "confetti"
            )
        ),
        SavedTheme(
            id = "minimal_white",
            name = "Minimal White",
            description = "Crisp architectural studio porcelain & slate",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#F8FAFC", bgBottomHex = "#E2E8F0", surfaceHex = "#FFFFFF",
                boardBgHex = "#FFFFFF", gridLineHex = "#CBD5E1", primaryHex = "#0F172A",
                secondaryHex = "#2563EB", xHex = "#0F172A", oHex = "#2563EB",
                textHex = "#0F172A", winLineHex = "#10B981", symbolStyle = "sharp",
                boardStyle = "solid", buttonStyle = "pill", cardStyle = "minimal",
                glowIntensity = 15, fontStyle = "modern", animationStyle = "snappy",
                soundProfile = "soft", backgroundEffect = "minimal", winEffect = "confetti"
            )
        ),
        SavedTheme(
            id = "premium_glass",
            name = "Premium Glass",
            description = "Frosted sapphire panes & subtle pearl glow",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#0F172A", bgBottomHex = "#1E293B", surfaceHex = "#1F2D45",
                boardBgHex = "#162236", gridLineHex = "#94A3B8", primaryHex = "#38BDF8",
                secondaryHex = "#E2E8F0", xHex = "#7DD3FC", oHex = "#F1F5F9",
                textHex = "#F8FAFC", winLineHex = "#34D399", symbolStyle = "double",
                boardStyle = "glass", buttonStyle = "pill", cardStyle = "glass",
                glowIntensity = 55, fontStyle = "modern", animationStyle = "smooth",
                soundProfile = "crystal", backgroundEffect = "glass", winEffect = "glow"
            )
        ),
        SavedTheme(
            id = "futuristic_hologram",
            name = "Futuristic Hologram",
            description = "Iridescent teal, prism violet & scanlines",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#040E1A", bgBottomHex = "#121C38", surfaceHex = "#0C1E38",
                boardBgHex = "#071429", gridLineHex = "#00F5D4", primaryHex = "#00F5D4",
                secondaryHex = "#9B5DE5", xHex = "#00F5D4", oHex = "#F15BB5",
                textHex = "#EBFBFF", winLineHex = "#FEE440", symbolStyle = "hollow",
                boardStyle = "hologram", buttonStyle = "glow", cardStyle = "glass",
                glowIntensity = 95, fontStyle = "futuristic", animationStyle = "pulse",
                soundProfile = "cosmic", backgroundEffect = "grid", winEffect = "shockwave"
            )
        ),
        SavedTheme(
            id = "cosmic_dark",
            name = "Cosmic Dark",
            description = "Void obsidian pierced by saffron & cyan stars",
            source = "builtin",
            config = ThemeConfig(
                bgTopHex = "#06060D", bgBottomHex = "#141024", surfaceHex = "#111021",
                boardBgHex = "#0B0A17", gridLineHex = "#FF9933", primaryHex = "#FF9933",
                secondaryHex = "#00E5FF", xHex = "#FF9933", oHex = "#00E5FF",
                textHex = "#F7F4EB", winLineHex = "#FFD166", symbolStyle = "royal",
                boardStyle = "outlined", buttonStyle = "glow", cardStyle = "bordered",
                glowIntensity = 82, fontStyle = "royal", animationStyle = "spring",
                soundProfile = "cosmic", backgroundEffect = "stars", winEffect = "burst"
            )
        )
    )

    val defaultTheme: SavedTheme
        get() = all.firstOrNull { it.id == "royal_gold" } ?: all.first()

    fun findById(id: String?): SavedTheme? =
        if (id.isNullOrBlank()) null else all.firstOrNull { it.id == id }
}
