package nerd.tuxmobil.fahrplan.congress.favoritesimport

import java.net.URLDecoder

/**
 * Parses the link which the web Fahrplan offers to transfer favorites to another device.
 *
 * Example: https://fahrplan.events.ccc.de/congress/2026/fahrplan/favorites/#import=v1&c=40c3&ids=a%2Cb
 */
class FavoritesLinkParser(private val conference: String) {

    private companion object {
        const val SUPPORTED_VERSION = "v1"
        val LINK_REGEX = """fahrplan\.events\.ccc\.de/[^\s#]*#([\w%=&,.~+-]+)""".toRegex(RegexOption.IGNORE_CASE)
    }

    /**
     * Returns the session IDs contained in the first favorites link found in the given [text].
     * The link can be surrounded by other text because apps might add some when sharing a link.
     */
    fun parse(text: String): FavoritesLinkParsingResult {
        val fragment = LINK_REGEX.find(text)?.groupValues?.get(1) ?: return FavoritesLinkParsingResult.Invalid
        val parameters = try {
            fragment.split("&").associate {
                it.substringBefore("=") to URLDecoder.decode(it.substringAfter("=", ""), "UTF-8")
            }
        } catch (_: IllegalArgumentException) {
            return FavoritesLinkParsingResult.Invalid
        }
        val linkConference = parameters["c"].orEmpty()
        val sessionIds = parameters["ids"].orEmpty()
            .split(",")
            .map { it.trim().trimEnd('.') }
            .filter { it.isNotEmpty() }
            .toSet()
        return when {
            parameters["import"] != SUPPORTED_VERSION -> FavoritesLinkParsingResult.Invalid
            linkConference.isEmpty() -> FavoritesLinkParsingResult.Invalid
            !linkConference.equals(conference, ignoreCase = true) -> FavoritesLinkParsingResult.OtherConference(linkConference)
            sessionIds.isEmpty() -> FavoritesLinkParsingResult.Invalid
            else -> FavoritesLinkParsingResult.Parsed(sessionIds)
        }
    }

}

sealed interface FavoritesLinkParsingResult {
    data class Parsed(val sessionIds: Set<String>) : FavoritesLinkParsingResult
    data class OtherConference(val conference: String) : FavoritesLinkParsingResult
    data object Invalid : FavoritesLinkParsingResult
}
