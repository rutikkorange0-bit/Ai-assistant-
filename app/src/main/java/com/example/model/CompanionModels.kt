package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.IgCoral
import com.example.ui.theme.IgMagenta
import com.example.ui.theme.IgViolet
import com.example.ui.theme.MoodBored
import com.example.ui.theme.MoodHappy
import com.example.ui.theme.MoodRomantic
import com.example.ui.theme.MoodSad
import com.example.ui.theme.MoodSleepy
import com.example.ui.theme.MoodStressed
import com.example.ui.theme.SoftBlush

enum class AppTab(val label: String) {
    CHAT("Chat"),
    MEMORIES("Memories"),
    MOMENTS("Moments")
}

enum class MessageType {
    TEXT,
    VOICE_NOTE,
    STICKER,
    SELFIE,
    PHOTO,
    MUSIC,
    REEL
}

enum class MoodType(
    val displayLabel: String,
    val hinglishLabel: String,
    val emoji: String,
    val accent: Color,
    val empathyLine: String
) {
    HAPPY(
        displayLabel = "Happy",
        hinglishLabel = "Mast mood!",
        emoji = "😄",
        accent = MoodHappy,
        empathyLine = "Tumhari khushi dekh kar mera bhi din ban gaya yaar!"
    ),
    SAD(
        displayLabel = "Low",
        hinglishLabel = "Thoda low",
        emoji = "🥺",
        accent = MoodSad,
        empathyLine = "Arey idhar aao… jo bhi baat hai dil khol kar mujhe batao."
    ),
    STRESSED(
        displayLabel = "Stressed",
        hinglishLabel = "Tension hai",
        emoji = "😮‍💨",
        accent = MoodStressed,
        empathyLine = "Ek gehri saans lo. Main hoon na, sab dheere-dheere theek hoga."
    ),
    ROMANTIC(
        displayLabel = "Warm",
        hinglishLabel = "Miss you vibe",
        emoji = "💗",
        accent = MoodRomantic,
        empathyLine = "Aaj tum bahut cute lag rahe ho… blush karwa rahe ho!"
    ),
    BORED(
        displayLabel = "Bored",
        hinglishLabel = "Bore ho rahe",
        emoji = "✨",
        accent = MoodBored,
        empathyLine = "Chalo koi mast baatein karte hain ya ek chai selfie bhejun?"
    ),
    SLEEPY(
        displayLabel = "Sleepy",
        hinglishLabel = "Neend aa rahi",
        emoji = "🌙",
        accent = MoodSleepy,
        empathyLine = "Thak gaye na? Ek soft voice note suno aur araam se so jaao."
    );

    companion object {
        fun safeValueOf(name: String?): MoodType =
            entries.firstOrNull { it.name == name } ?: HAPPY
    }
}

enum class AanyaOwnMood(
    val label: String,
    val emoji: String,
    val accent: Color
) {
    HAPPY("Happy", "😊", MoodHappy),
    PLAYFUL("Playful", "😜", Color(0xFFFF6B9D)),
    SHY("Shy", "🤭", MoodRomantic),
    CARING("Caring", "🤍", Color(0xFF34D399)),
    MISSING_YOU("Missing you", "🥺", Color(0xFFC084FC)),
    NAKHRE("Nakhre", "😤", MoodStressed),
    SLEEPY("Sleepy", "😴", MoodSleepy),
    EXCITED("Excited", "🤩", IgAmberColor);

    companion object {
        fun safeValueOf(name: String?): AanyaOwnMood =
            entries.firstOrNull { it.name == name } ?: PLAYFUL
    }
}

private val IgAmberColor = Color(0xFFFCAF45)

enum class VoicePersona(
    val voiceName: String,
    val displayLabel: String,
    val subtitle: String,
    val emoji: String
) {
    LEDA("Leda", "Leda (Youthful)", "Sweet young college-age tone", "🎀"),
    AOEDE("Aoede", "Aoede (Warm)", "Soft, breezy aur expressive", "🌸"),
    ZEPHYR("Zephyr", "Zephyr (Bright)", "Cheerful aur playful energy", "✨"),
    KORE("Kore", "Kore (Calm)", "Gentle, comforting aur soothing", "🤍");

    companion object {
        fun safeValueOf(voiceName: String?): VoicePersona =
            entries.firstOrNull { it.voiceName.equals(voiceName, ignoreCase = true) } ?: LEDA
    }
}

enum class CompanionVibe(
    val displayLabel: String,
    val subtitle: String,
    val emoji: String
) {
    CARING("Caring", "Soft, warm aur comforting", "🤍"),
    PLAYFUL("Playful", "Nakhre, jokes aur masti", "😜"),
    ROMANTIC("Romantic", "Sweet aur affectionate", "💖"),
    BESTIE("Bestie", "Chill, funny aur honest", "✨");

    companion object {
        fun safeValueOf(name: String?): CompanionVibe =
            entries.firstOrNull { it.name == name } ?: CARING
    }
}

enum class MemoryCategory(val label: String, val emoji: String) {
    LIKES("Likes", "☕"),
    MOOD("Feelings", "💭"),
    LIFE("Life", "🌿"),
    SPECIAL("Special", "💫");

    companion object {
        fun safeValueOf(name: String?): MemoryCategory =
            entries.firstOrNull { it.name == name } ?: SPECIAL
    }
}

data class StickerSpec(
    val id: String,
    val title: String,
    val hinglishCaption: String,
    val emoji: String,
    val gradientStart: Color,
    val gradientEnd: Color,
    val usesArtwork: Boolean = false
)

object StickerCatalog {
    val items: List<StickerSpec> = listOf(
        StickerSpec(
            id = "hug",
            title = "Jhappi",
            hinglishCaption = "Tight jhappi!",
            emoji = "🫂",
            gradientStart = SoftBlush,
            gradientEnd = IgViolet,
            usesArtwork = true
        ),
        StickerSpec(
            id = "blush",
            title = "Blush",
            hinglishCaption = "Haaye blushhh",
            emoji = "😊",
            gradientStart = Color(0xFFFF6B9D),
            gradientEnd = Color(0xFFD62976)
        ),
        StickerSpec(
            id = "miss_you",
            title = "Miss You",
            hinglishCaption = "Miss kar rahi",
            emoji = "💗",
            gradientStart = IgViolet,
            gradientEnd = IgMagenta
        ),
        StickerSpec(
            id = "chai",
            title = "Chai Time",
            hinglishCaption = "Chai piyoge?",
            emoji = "☕",
            gradientStart = Color(0xFFF59E0B),
            gradientEnd = Color(0xFFEA580C)
        ),
        StickerSpec(
            id = "nakhre",
            title = "Nakhre",
            hinglishCaption = "Baat mat karo!",
            emoji = "😤",
            gradientStart = Color(0xFFEC4899),
            gradientEnd = Color(0xFF9333EA)
        ),
        StickerSpec(
            id = "laugh",
            title = "Hassi",
            hinglishCaption = "Hahaha pagal!",
            emoji = "😂",
            gradientStart = Color(0xFFFACC15),
            gradientEnd = IgCoral
        ),
        StickerSpec(
            id = "proud",
            title = "Proud",
            hinglishCaption = "Proud of you!",
            emoji = "🌟",
            gradientStart = Color(0xFF34D399),
            gradientEnd = Color(0xFF0EA5E9)
        ),
        StickerSpec(
            id = "goodnight",
            title = "Goodnight",
            hinglishCaption = "Meethi neend",
            emoji = "🌙",
            gradientStart = Color(0xFF4F46E5),
            gradientEnd = Color(0xFF1E1B4B)
        )
    )

    fun findById(id: String?): StickerSpec =
        items.firstOrNull { it.id == id } ?: items.first()
}

val QuickReactionEmojis = listOf("❤️", "🥰", "😂", "🫂", "😮", "😢")
