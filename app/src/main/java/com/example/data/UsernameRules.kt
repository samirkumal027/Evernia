package com.example.data

object UsernameRules {

    private val VALID_INPUT_REGEX = Regex("^[a-zA-Z0-9._\\- ]+$")

    /**
     * Produces the case-insensitive canonical key stored in Firestore `usernames/{key}`
     * and the local offline registry. Matches Firestore `isValidId` (`^[a-zA-Z0-9_\-]+$`).
     */
    fun normalizeKey(raw: String): String =
        raw.trim()
            .lowercase()
            .replace(Regex("[.\\s]+"), "_")
            .replace(Regex("[^a-z0-9_\\-]"), "")
            .replace(Regex("_+"), "_")
            .trim('_', '-')
            .take(36)

    /**
     * Returns an actionable error message if invalid, or null if valid.
     */
    fun validate(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return "Display name / username is mandatory. Please enter a name to continue."
        }
        if (trimmed.length < 3) {
            return "Username must be at least 3 characters."
        }
        if (trimmed.length > 36) {
            return "Username must be 36 characters or fewer."
        }
        if (!VALID_INPUT_REGEX.matches(trimmed)) {
            return "Use English letters, numbers, spaces, dots, dashes, or underscores."
        }
        val key = normalizeKey(trimmed)
        if (key.length < 3) {
            return "Please include at least 3 letters or numbers."
        }
        return null
    }

    /**
     * Generates clean alternative usernames that do not collide (case-insensitively)
     * with any key in [takenKeys].
     */
    fun generateSuggestions(raw: String, takenKeys: Set<String>, limit: Int = 6): List<String> {
        val normalizedTaken = takenKeys.map { normalizeKey(it) }.toSet()
        val baseRaw = normalizeKey(raw).ifBlank { "evernia" }.take(20)
        val candidates = listOf(
            "${baseRaw}_world",
            "${baseRaw}_np",
            "${baseRaw}_01",
            "${baseRaw}_27",
            "${baseRaw}_pro",
            "${baseRaw}_official",
            "the_${baseRaw}",
            "${baseRaw}_x",
            "${baseRaw}_99",
            "${baseRaw}_108",
            "${baseRaw}_hub",
            "${baseRaw}_2026",
        )
        return candidates
            .map { it.take(32) }
            .filter { normalizeKey(it) !in normalizedTaken && normalizeKey(it) != baseRaw }
            .distinctBy { normalizeKey(it) }
            .take(limit)
    }
}
