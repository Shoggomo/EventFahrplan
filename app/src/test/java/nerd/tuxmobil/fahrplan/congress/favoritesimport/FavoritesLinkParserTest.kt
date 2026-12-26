package nerd.tuxmobil.fahrplan.congress.favoritesimport

import com.google.common.truth.Truth.assertThat
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesLinkParsingResult.Invalid
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesLinkParsingResult.OtherConference
import nerd.tuxmobil.fahrplan.congress.favoritesimport.FavoritesLinkParsingResult.Parsed
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class FavoritesLinkParserTest {

    companion object {
        private const val PAGE = "https://fahrplan.events.ccc.de/congress/2026/fahrplan/favorites/"
        private const val ID_1 = "00000000-0000-4000-8000-000000000001"
        private const val ID_2 = "00000000-0000-4000-8000-000000000002"
        private const val LINK = "$PAGE#import=v1&c=40c3&ids=$ID_1%2C$ID_2"

        @JvmStatic
        fun data() = listOf(
            arrayOf("encoded comma", LINK, Parsed(setOf(ID_1, ID_2))),
            arrayOf("plain comma", "$PAGE#import=v1&c=40c3&ids=$ID_1,$ID_2", Parsed(setOf(ID_1, ID_2))),
            arrayOf("other parameter order", "$PAGE#ids=$ID_1&c=40C3&import=v1", Parsed(setOf(ID_1))),
            arrayOf("duplicate and empty ids", "$PAGE#import=v1&c=40c3&ids=$ID_1%2C%2C$ID_1%2C", Parsed(setOf(ID_1))),
            arrayOf("surrounding text", "My favorites:\n<$LINK>.\nSee you!", Parsed(setOf(ID_1, ID_2))),
            arrayOf("end of sentence", "See $LINK.", Parsed(setOf(ID_1, ID_2))),
            arrayOf("other conference", "$PAGE#import=v1&c=39c3&ids=$ID_1", OtherConference("39c3")),
            arrayOf("missing conference", "$PAGE#import=v1&ids=$ID_1", Invalid),
            arrayOf("unsupported version", "$PAGE#import=v2&c=40c3&ids=$ID_1", Invalid),
            arrayOf("missing ids", "$PAGE#import=v1&c=40c3&ids=", Invalid),
            arrayOf("missing fragment", PAGE, Invalid),
            arrayOf("malformed encoding", "$PAGE#import=v1&c=40c3&ids=$ID_1%2", Invalid),
            arrayOf("other website", "https://example.com/#import=v1&c=40c3&ids=$ID_1", Invalid),
            arrayOf("empty text", "", Invalid),
        )
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("data")
    fun parse(@Suppress("UNUSED_PARAMETER") description: String, text: String, expected: FavoritesLinkParsingResult) {
        assertThat(FavoritesLinkParser("40c3").parse(text)).isEqualTo(expected)
    }

}
