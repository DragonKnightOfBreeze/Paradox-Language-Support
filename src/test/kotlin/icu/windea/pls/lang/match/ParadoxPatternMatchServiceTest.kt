package icu.windea.pls.lang.match

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxPatternMatchService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPatternMatchServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/match_service")
        markConfigDirectory("features/match_service/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun sampleElement(): ParadoxScriptPropertyKey {
        markFileInfo(ParadoxGameType.Stellaris, "common/composite_items/00_pattern.txt")
        myFixture.configureByText("00_pattern.txt", "<caret>sample_key = yes")
        return myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
    }

    // region matches

    @Test
    fun matches_contextDirectGlobAndAntAndRegex() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val globExpr = CwtDataExpression.resolve("glob:item_*", CwtDataExpressionRole.Key)
        val globCtx = ParadoxPatternMatchContext(element, globExpr, configGroup)
        assertTrue(ParadoxPatternMatchService.matches(globCtx, "item_alpha", ignoreCase = false))
        assertFalse(ParadoxPatternMatchService.matches(globCtx, "ITEM_alpha", ignoreCase = false))
        assertTrue(ParadoxPatternMatchService.matches(globCtx, "ITEM_alpha", ignoreCase = true))

        val antExpr = CwtDataExpression.resolve("ant:a/*/z", CwtDataExpressionRole.Key)
        val antCtx = ParadoxPatternMatchContext(element, antExpr, configGroup)
        assertTrue(ParadoxPatternMatchService.matches(antCtx, "a/b/z", ignoreCase = false))
        assertFalse(ParadoxPatternMatchService.matches(antCtx, "a/b/c/z", ignoreCase = false))

        val regexExpr = CwtDataExpression.resolve("re.i:^mod_[0-9]+$", CwtDataExpressionRole.Key)
        val regexCtx = ParadoxPatternMatchContext(element, regexExpr, configGroup)
        assertTrue(ParadoxPatternMatchService.matches(regexCtx, "MOD_42", ignoreCase = false))
    }

    @Test
    fun matches_exactEqualityAndEmptyBoundaries() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        assertTrue(ParadoxPatternMatchService.matches("exact_key", "exact_key", element, configGroup))
        assertTrue(ParadoxPatternMatchService.matches("", "", element, configGroup))
        assertFalse(ParadoxPatternMatchService.matches("non_empty", "", element, configGroup))
        assertFalse(ParadoxPatternMatchService.matches("ab", "abc", element, configGroup, startIndex = 2))
        assertFalse(ParadoxPatternMatchService.matches("ab", "abc", element, configGroup, startIndex = -1))
    }

    @Test
    fun matches_startIndex_prefixStrictlyCaseSensitiveWhileSuffixRespectsIgnoreCase() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val pattern = "pre_glob:item_*"
        // Matching case prefix + matching suffix
        assertTrue(ParadoxPatternMatchService.matches(pattern, "pre_item_1", element, configGroup, startIndex = 4, ignoreCase = false))
        // Case-insensitive suffix succeeds when prefix case matches exactly
        assertTrue(ParadoxPatternMatchService.matches(pattern, "pre_ITEM_1", element, configGroup, startIndex = 4, ignoreCase = true))
        // Mismatched case in prefix [0, startIndex) always fails even when ignoreCase = true
        assertFalse(ParadoxPatternMatchService.matches(pattern, "PRE_item_1", element, configGroup, startIndex = 4, ignoreCase = true))
        assertFalse(ParadoxPatternMatchService.matches(pattern, "PRE_ITEM_1", element, configGroup, startIndex = 4, ignoreCase = true))
    }

    @Test
    fun matches_nonPatternExpressionReturnsFalse() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        assertFalse(ParadoxPatternMatchService.matches("scalar", "anything", element, configGroup))
        assertFalse(ParadoxPatternMatchService.matches("alpha", "ALPHA", element, configGroup, ignoreCase = true))
    }

    // endregion

    // region find & filter

    @Test
    fun find_fastPathExactKeyBeforePatternEntries() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val map = linkedMapOf(
            "glob:pre_*" to "pattern_val",
            "pre_exact" to "exact_val",
        )

        assertEquals("exact_val", ParadoxPatternMatchService.find(map, "pre_exact", element, configGroup))
        assertEquals("pattern_val", ParadoxPatternMatchService.find(map, "pre_other", element, configGroup))
        assertNull(ParadoxPatternMatchService.find(map, "other_key", element, configGroup))
    }

    @Test
    fun find_respectsStartIndexAndIgnoreCase() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val map = mapOf(
            "ns@re:^id_[0-9]+$" to "matched",
        )

        assertEquals("matched", ParadoxPatternMatchService.find(map, "ns@ID_99", element, configGroup, startIndex = 3, ignoreCase = true))
        assertNull(ParadoxPatternMatchService.find(map, "NS@ID_99", element, configGroup, startIndex = 3, ignoreCase = true))
    }

    @Test
    fun filter_collectsAllMatchingPatternValuesOrSingletonOnExactHit() {
        val element = sampleElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val map = linkedMapOf(
            "glob:item_*" to "glob_hit",
            "re:^item_[a-z]+$" to "regex_hit",
            "glob:other_*" to "other_miss",
            "exact_only" to "exact_hit",
        )

        val patternHits = ParadoxPatternMatchService.filter(map, "item_beta", element, configGroup).toList()
        assertEquals(listOf("glob_hit", "regex_hit"), patternHits)

        val exactHits = ParadoxPatternMatchService.filter(map, "exact_only", element, configGroup).toList()
        assertEquals(listOf("exact_hit"), exactHits)

        val emptyHits = ParadoxPatternMatchService.filter(map, "missing_key", element, configGroup).toList()
        assertTrue(emptyHits.isEmpty())
    }

    // endregion
}
