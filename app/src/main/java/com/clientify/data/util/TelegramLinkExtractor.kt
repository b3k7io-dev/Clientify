package com.clientify.data.util

data class ExtractedTgCandidates(
    val standardHandles: List<String>,
    val channelOnlyHandles: List<String>
) {
    val hasAny: Boolean get() = standardHandles.isNotEmpty() || channelOnlyHandles.isNotEmpty()
}

object TelegramLinkExtractor {
    private val NON_PERSONAL_HANDLES = setOf(
        "joinchat", "share", "iv", "s", "c", "addstickers", "addemoji",
        "proxy", "socks", "setlanguage", "bg", "login", "confirm", "boost",
        "durov", "telegram", "tginfo", "contest", "jobs", "press"
    )

    private val NON_PERSONAL_SUFFIXES = listOf("bot", "_bot")

    private val TG_URL_REGEX = Regex(
        """(?:https?://)?(?:www\.)?(?:t\.me|telegram\.me|telegram\.dog)/([A-Za-z][A-Za-z0-9_]{3,31})(?![A-Za-z0-9_]|/[A-Za-z0-9_])""",
        RegexOption.IGNORE_CASE
    )

    private val TG_PREVIEW_REGEX = Regex(
        """(?:https?://)?(?:www\.)?(?:t\.me|telegram\.me|telegram\.dog)/s/([A-Za-z][A-Za-z0-9_]{3,31})(?![A-Za-z0-9_])""",
        RegexOption.IGNORE_CASE
    )

    private val TG_POST_REGEX = Regex(
        """(?:https?://)?(?:www\.)?(?:t\.me|telegram\.me|telegram\.dog)/([A-Za-z][A-Za-z0-9_]{3,31})/\d+(?![A-Za-z0-9_])""",
        RegexOption.IGNORE_CASE
    )

    private val TG_RESOLVE_REGEX = Regex(
        """tg://resolve\?domain=([A-Za-z][A-Za-z0-9_]{3,31})(?![A-Za-z0-9_])""",
        RegexOption.IGNORE_CASE
    )

    private val AT_MENTION_REGEX = Regex(
        """(?<![A-Za-z0-9_.])@([A-Za-z][A-Za-z0-9_]{3,31})(?!\.[A-Za-z]{2,})"""
    )

    fun isPersonalUsername(raw: String): Boolean {
        val clean = raw.trim()
            .removePrefix("@")
            .substringBefore("?")
            .substringBefore("/")
            .trimEnd('.', ',', ';', ':', '!', '?', ')', '/')
        if (clean.length < 4 || clean.length > 32) return false
        if (clean.contains("+")) return false
        val lower = clean.lowercase()
        if (lower in NON_PERSONAL_HANDLES) return false
        if (NON_PERSONAL_SUFFIXES.any { lower.endsWith(it) && lower.length > it.length + 2 }) {
            return false
        }
        return clean.matches(Regex("""^[A-Za-z][A-Za-z0-9_]{3,31}$"""))
    }

    fun extractPersonalHandles(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val seenLower = HashSet<String>()
        val result = ArrayList<String>()

        fun addIfValid(handle: String) {
            if (isPersonalUsername(handle) && seenLower.add(handle.lowercase())) {
                result.add(handle)
            }
        }

        TG_URL_REGEX.findAll(text).forEach { match -> addIfValid(match.groupValues[1]) }
        TG_RESOLVE_REGEX.findAll(text).forEach { match -> addIfValid(match.groupValues[1]) }
        AT_MENTION_REGEX.findAll(text).forEach { match -> addIfValid(match.groupValues[1]) }

        return result
    }

    fun extractPersonalLinks(text: String): List<String> {
        return extractPersonalHandles(text).map { "https://t.me/$it" }
    }

    fun extractChannelOnlyHandles(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val seenLower = HashSet<String>()
        val result = ArrayList<String>()

        fun addIfValid(handle: String) {
            if (isPersonalUsername(handle) && seenLower.add(handle.lowercase())) {
                result.add(handle)
            }
        }

        TG_PREVIEW_REGEX.findAll(text).forEach { match -> addIfValid(match.groupValues[1]) }
        TG_POST_REGEX.findAll(text).forEach { match -> addIfValid(match.groupValues[1]) }

        return result
    }

    fun extractCandidates(text: String): ExtractedTgCandidates {
        if (text.isBlank()) return ExtractedTgCandidates(emptyList(), emptyList())
        val standard = extractPersonalHandles(text)
        val standardLower = standard.map { it.lowercase() }.toSet()
        val channelOnly = extractChannelOnlyHandles(text).filter { it.lowercase() !in standardLower }
        return ExtractedTgCandidates(standardHandles = standard, channelOnlyHandles = channelOnly)
    }

    fun hasAnyTelegramReference(text: String): Boolean {
        return extractPersonalHandles(text).isNotEmpty() || extractChannelOnlyHandles(text).isNotEmpty()
    }

    fun normalizeUsername(contactValue: String): String? {
        val trimmed = contactValue.trim().trimEnd('.', ',', ';', ':', '!', '?', ')', '/')
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("@")) {
            val u = trimmed.removePrefix("@").trim().trimEnd('.', ',', ';', ':', '!', '?', ')', '/')
            return if (isPersonalUsername(u)) u else null
        }
        val resolveMatch = TG_RESOLVE_REGEX.find(trimmed)
        if (resolveMatch != null) {
            val u = resolveMatch.groupValues[1]
            return if (isPersonalUsername(u)) u else null
        }
        val urlMatch = TG_URL_REGEX.find(trimmed)
        if (urlMatch != null) {
            val u = urlMatch.groupValues[1]
            return if (isPersonalUsername(u)) u else null
        }
        return if (isPersonalUsername(trimmed)) trimmed else null
    }

    fun formatHandle(contactValue: String): String {
        val u = normalizeUsername(contactValue)
        return if (u != null) "@$u" else contactValue
    }
}
