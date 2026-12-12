package icu.windea.pls.base.settings

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ChronicleSettings
 */
@RunWith(Enclosed::class)
class ChronicleSettingsTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        @Test
        fun state_ignoredFileNameSet_parsesDelimitedNames() {
            val state = ChronicleSettings.State()
            Assert.assertTrue(state.ignoredFileNameSet.isEmpty())

            state.ignoredFileNames = " readme.txt, changelog.txt , notes.txt , "
            Assert.assertEquals(setOf("readme.txt", "changelog.txt", "notes.txt"), state.ignoredFileNameSet)

            state.ignoredFileNames = ""
            Assert.assertTrue(state.ignoredFileNameSet.isEmpty())
        }

        @Test
        fun hierarchyState_showDefinitionsInCallHierarchyByBindings_handlesEmptyAndNulls() {
            val state = ChronicleSettings.HierarchyState()
            Assert.assertTrue(state.showDefinitionsInCallHierarchyByBindings(null, null))

            state.definitionTypeBindingsInCallHierarchy["event"] = "scripted_trigger"
            Assert.assertTrue(state.showDefinitionsInCallHierarchyByBindings(null, null))
        }
    }

    @RunWith(JUnit4::class)
    @TestDataPath("\$CONTENT_ROOT/testData")
    class HierarchyBindingsPlatformTests : BasePlatformTestCase(), ChronicleTestScope {
        override fun setUp() {
            super.setUp()
            markIntegrationTest()
            initConfigGroups(project, ParadoxGameType.Stellaris)
        }

        override fun tearDown() {
            clearIntegrationTest()
            super.tearDown()
        }

        @Test
        fun showDefinitionsInCallHierarchyByBindings_matchesConfiguredTypes() {
            markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/hierarchy_test_triggers.txt")
            myFixture.configureByText("hierarchy_test_triggers.txt", "<caret>my_trigger = { always = yes }")
            val triggerProperty = PsiTreeUtil.getParentOfType(myFixture.findElementAtCaret(), ParadoxScriptProperty::class.java, false)
            val triggerInfo = triggerProperty?.definitionInfo
            Assert.assertNotNull(triggerInfo)

            markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/hierarchy_test_effects.txt")
            myFixture.configureByText("hierarchy_test_effects.txt", "<caret>my_effect = { }")
            val effectProperty = PsiTreeUtil.getParentOfType(myFixture.findElementAtCaret(), ParadoxScriptProperty::class.java, false)
            val effectInfo = effectProperty?.definitionInfo
            Assert.assertNotNull(effectInfo)

            val state = ChronicleSettings.HierarchyState()
            Assert.assertTrue(state.showDefinitionsInCallHierarchyByBindings(triggerInfo, effectInfo))

            // Unmatched root binding falls back to showing definitions
            state.definitionTypeBindingsInCallHierarchy["event"] = "scripted_effect"
            Assert.assertTrue(state.showDefinitionsInCallHierarchyByBindings(triggerInfo, effectInfo))

            // Matched root binding restricts child definitions to configured types
            state.definitionTypeBindingsInCallHierarchy["scripted_trigger"] = "scripted_effect"
            Assert.assertTrue(state.showDefinitionsInCallHierarchyByBindings(triggerInfo, effectInfo))
            Assert.assertFalse(state.showDefinitionsInCallHierarchyByBindings(triggerInfo, triggerInfo))

            // Delimited binding values allow matching any listed expression
            state.definitionTypeBindingsInCallHierarchy["scripted_trigger"] = "scripted_effect, scripted_trigger"
            Assert.assertTrue(state.showDefinitionsInCallHierarchyByBindings(triggerInfo, triggerInfo))
        }
    }
}
