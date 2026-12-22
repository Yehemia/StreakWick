package id.streakwick.app.data.domain

object UsernameNormalizer {
    private val ALLOWED_USERNAME_REGEX = Regex("^[a-z0-9._]+$")
    private val MULTIPLE_SPACES_REGEX = Regex("\\s+")

    fun normalizeUsername(raw: String): String =
        raw.trim().trimStart('@').trim().lowercase()

    fun isValidUsername(normalized: String): Boolean =
        normalized.isNotEmpty() && ALLOWED_USERNAME_REGEX.matches(normalized)

    fun normalizeGroupName(raw: String): String =
        raw.trim().replace(MULTIPLE_SPACES_REGEX, " ")

    fun groupComparisonKey(raw: String): String =
        normalizeGroupName(raw).lowercase()
}
