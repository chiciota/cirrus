package io.github.chiciota.cirrus.domain

/** A version such as `1.2.0` or `v1.2`. Anything after a dash marks a build that came before it. */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val isPreRelease: Boolean,
) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int = compareValuesBy(
        this,
        other,
        AppVersion::major,
        AppVersion::minor,
        AppVersion::patch,
        { !it.isPreRelease },
    )

    companion object {
        private val Format = Regex("""v?(\d{1,6})\.(\d{1,6})(?:\.(\d{1,6}))?(-[\w.+-]+)?""")

        /** Null when [text] is not a version, so an odd release name is never announced. */
        fun parse(text: String): AppVersion? {
            val (major, minor, patch, suffix) = Format.matchEntire(text.trim())?.destructured ?: return null
            return AppVersion(
                major = major.toInt(),
                minor = minor.toInt(),
                patch = patch.toIntOrNull() ?: 0,
                isPreRelease = suffix.isNotEmpty(),
            )
        }

        fun isNewer(candidate: String, installed: String): Boolean {
            val new = parse(candidate) ?: return false
            val old = parse(installed) ?: return false
            return new > old
        }
    }
}
