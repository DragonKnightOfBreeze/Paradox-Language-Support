package icu.windea.pls.core.match

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * @see MatchService
 */
class MatchServiceTest {
    // region matchesPattern(s)

    @Test
    fun matchesPattern_matchesGlobAndRejectsMismatch() {
        assertTrue(MatchService.matchesPattern("abc", "a*"))
        assertTrue(MatchService.matchesPattern("abc", "a?c"))
        assertFalse(MatchService.matchesPattern("abc", "x*"))
    }

    @Test
    fun matchesPattern_nullInputNeverMatches() {
        assertFalse(MatchService.matchesPattern(null, "*"))
    }

    @Test
    fun matchesPattern_respectsIgnoreCase() {
        assertFalse(MatchService.matchesPattern("ABC", "abc"))
        assertTrue(MatchService.matchesPattern("ABC", "abc", ignoreCase = true))
    }

    @Test
    fun matchesPatterns_anyMatch_forGlob() {
        assertTrue(MatchService.matchesPatterns("abc", "bc*;ab*"))
        assertTrue(MatchService.matchesPatterns("abc", "bc*;ab*;"))
        assertTrue(MatchService.matchesPatterns("abc", ";bc*;ab*"))
        assertTrue(MatchService.matchesPatterns("abc", ";;bc*;ab*;;"))
    }

    @Test
    fun matchesPatterns_noPatternMatchesReturnsFalse() {
        assertFalse(MatchService.matchesPatterns("abc", "x*;y*"))
        assertFalse(MatchService.matchesPatterns("abc", ""))
    }

    @Test
    fun matchesPatterns_trimsWhitespaceAroundPatterns() {
        assertTrue(MatchService.matchesPatterns("abc", " x* ; ab* "))
    }

    @Test
    fun matchesPatterns_supportsCustomDelimiter() {
        assertTrue(MatchService.matchesPatterns("abc", "x*,ab*", delimiter = ','))
        // `;` is no longer a delimiter, so the whole text is a single pattern
        assertFalse(MatchService.matchesPatterns("abc", "x*;ab*", delimiter = ','))
    }

    @Test
    fun matchesPatterns_nullInputNeverMatches() {
        assertFalse(MatchService.matchesPatterns(null, "*"))
    }

    @Test
    fun matchesPatterns_respectsIgnoreCase() {
        assertFalse(MatchService.matchesPatterns("ABC", "x*;abc"))
        assertTrue(MatchService.matchesPatterns("ABC", "x*;abc", ignoreCase = true))
    }

    // endregion

    // region matchesAntPattern(s)

    @Test
    fun matchesAntPattern_singleStarStaysWithinOneSegment() {
        assertTrue(MatchService.matchesAntPattern("/foo/bar/name", "/foo/bar/*"))
        assertFalse(MatchService.matchesAntPattern("/foo/bar/name", "/foo/*"))
    }

    @Test
    fun matchesAntPattern_doubleStarCrossesSegments() {
        assertTrue(MatchService.matchesAntPattern("/foo/bar/name", "/foo/**"))
        assertTrue(MatchService.matchesAntPattern("/foo/bar/name", "**/name"))
    }

    @Test
    fun matchesAntPattern_nullInputNeverMatches() {
        assertFalse(MatchService.matchesAntPattern(null, "**"))
    }

    @Test
    fun matchesAntPattern_respectsIgnoreCase() {
        assertFalse(MatchService.matchesAntPattern("/Foo/Bar", "/foo/bar"))
        assertTrue(MatchService.matchesAntPattern("/Foo/Bar", "/foo/bar", ignoreCase = true))
    }

    @Test
    fun matchesAntPattern_supportsCustomSeparator() {
        assertTrue(MatchService.matchesAntPattern("foo\\bar", "foo\\*", separator = '\\'))
        assertFalse(MatchService.matchesAntPattern("foo/bar", "foo\\*", separator = '\\'))
    }

    @Test
    fun matchesAntPattern_trimSeparatorControlsLeadingAndTrailingSeparators() {
        assertTrue(MatchService.matchesAntPattern("/foo/bar/", "foo/bar"))
        assertFalse(MatchService.matchesAntPattern("/foo/bar/", "foo/bar", trimSeparator = false))
    }

    @Test
    fun matchesAntPatterns_anyMatch_forAnt() {
        assertTrue(MatchService.matchesAntPatterns("/foo/bar/name", "/bar/*;/foo/bar/*"))
        assertTrue(MatchService.matchesAntPatterns("/foo/bar/name", "/bar/*;/foo/bar/*;"))
        assertTrue(MatchService.matchesAntPatterns("/foo/bar/name", ";/bar/*;/foo/bar/*"))
        assertTrue(MatchService.matchesAntPatterns("/foo/bar/name", ";;/bar/*;/foo/bar/*;;"))
    }

    @Test
    fun matchesAntPatterns_noPatternMatchesReturnsFalse() {
        assertFalse(MatchService.matchesAntPatterns("/foo/bar/name", "/bar/*;/baz/**"))
    }

    @Test
    fun matchesAntPatterns_supportsCustomDelimiterAndSeparator() {
        assertTrue(MatchService.matchesAntPatterns("foo.bar.name", "bar.*,foo.bar.*", delimiter = ',', separator = '.'))
    }

    @Test
    fun matchesAntPatterns_nullInputNeverMatches() {
        assertFalse(MatchService.matchesAntPatterns(null, "**"))
    }

    // endregion

    // region matchesRegex

    @Test
    fun matchesRegex_requiresFullMatch() {
        assertTrue(MatchService.matchesRegex("abc123", "[a-z]+\\d+"))
        assertFalse(MatchService.matchesRegex("abc123x", "[a-z]+\\d+"))
    }

    @Test
    fun matchesRegex_nullInputNeverMatches() {
        assertFalse(MatchService.matchesRegex(null, ".*"))
    }

    @Test
    fun matchesRegex_respectsIgnoreCase() {
        assertFalse(MatchService.matchesRegex("ABC", "abc"))
        assertTrue(MatchService.matchesRegex("ABC", "abc", ignoreCase = true))
    }

    // endregion
}
