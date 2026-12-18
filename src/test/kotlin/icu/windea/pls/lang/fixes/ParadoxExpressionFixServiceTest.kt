package icu.windea.pls.lang.fixes

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.psi.ParadoxExpressionElement
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxExpressionFixService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxExpressionFixServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Similarity Fixes

    @Test
    fun collectSimilarityBasedFixes_singleMatch_addsDirectFixOnly() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configs = listOf(
            CwtValueConfig.mock(configGroup, "alpha_mode"),
            CwtValueConfig.mock(configGroup, "completely_different"),
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>alpha_mod")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!

        val result = mutableListOf<LocalQuickFix>()
        ParadoxExpressionFixService.collectSimilarityBasedFixes(element, configs, result)

        assertEquals(1, result.size)
        assertTrue(result.single() is ReplaceWithSimilarExpressionFix)
        assertEquals(
            ChronicleInspectionBundle.message("fix.replaceWithSimilarExpression.name", "alpha_mode"),
            (result.single() as ReplaceWithSimilarExpressionFix).text
        )
    }

    @Test
    fun collectSimilarityBasedFixes_multipleMatches_addsDirectAndListFixes() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configs = listOf(
            CwtValueConfig.mock(configGroup, "mode_alpha"),
            CwtValueConfig.mock(configGroup, "mode_alphi"),
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>mode_alph")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!

        val result = mutableListOf<LocalQuickFix>()
        ParadoxExpressionFixService.collectSimilarityBasedFixes(element, configs, result)

        assertTrue(result.any { it is ReplaceWithSimilarExpressionFix })
        assertTrue(result.any { it is ReplaceWithSimilarExpressionInListFix })
    }

    @Test
    fun collectSimilarityBasedFixes_exactMatch_excluded() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configs = listOf(CwtValueConfig.mock(configGroup, "exact_value"))
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>exact_value")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!

        val result = mutableListOf<LocalQuickFix>()
        ParadoxExpressionFixService.collectSimilarityBasedFixes(element, configs, result)

        assertTrue(result.isEmpty())
    }

    // endregion

    // region Localisation Reference Fixes

    @Test
    fun collectLocalisationReferenceFixes_localisationExpression_addsGenerateFixes() {
        myFixture.enableInspections(icu.windea.pls.lang.inspections.script.expression.UnresolvedExpressionInspection::class.java)
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configs = listOf(CwtValueConfig.mock(configGroup, "localisation"))
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "title = <caret>MY_MISSING_LOC")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!

        val result = mutableListOf<LocalQuickFix>()
        ParadoxExpressionFixService.collectLocalisationReferenceFixes(element, configs, result)

        assertEquals(2, result.size)
        assertTrue(result[0] is GenerateLocalisationsFix)
        assertTrue(result[1] is GenerateLocalisationsInFileFix)
    }

    // endregion

    // region Goto Target & Goto Config Fixes

    @Test
    fun collectGotoTargetFixes_existingDefinition_addsGotoTargetFix() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_types/00_types.txt")
        myFixture.configureByText("00_types.txt", "my_target = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configs = listOf(CwtValueConfig.mock(configGroup, "<test_type>"))
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "ref = <caret>my_target")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxExpressionElement>(withSelf = true)!!

        val result = mutableListOf<LocalQuickFix>()
        ParadoxExpressionFixService.collectGotoTargetFixes(element, configs, result)

        assertEquals(1, result.size)
        val fix = result.single() as GotoTargetFix
        assertEquals(ChronicleInspectionBundle.message("fix.gotoTarget.fix.definition", "my_target"), fix.text)
    }

    @Test
    fun collectGotoConfigFixes_typeAndEnum_addsGotoConfigFixes() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configs = listOf(CwtValueConfig.mock(configGroup, "<test_type>"))
        markFileInfo(ParadoxGameType.Stellaris, "common/test_types/test.txt")
        myFixture.configureByText("test.txt", "first_type = { snippet_def = <caret>test }")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxExpressionElement>(withSelf = true)!!

        val realConfigs = ParadoxConfigManager.getConfigs(element)
        assertTrue(realConfigs.isNotEmpty())

        val result = mutableListOf<LocalQuickFix>()
        ParadoxExpressionFixService.collectGotoConfigFixes(element, configs, result)

        assertEquals(1, result.size)
        val fix = result.single() as GotoConfigFix
        assertEquals(ChronicleInspectionBundle.message("fix.gotoConfig.fix.type", "test_type"), fix.text)
    }

    // endregion
}
