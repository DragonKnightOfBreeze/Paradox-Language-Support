package icu.windea.pls.lang.inspections.script.common

import com.intellij.psi.PsiElement
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.util.ParadoxRecursionManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see UnsupportedRecursionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnsupportedRecursionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(UnsupportedRecursionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun nonRecursive_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt") {
            """
            @a = 1
            @b = @[ a + 1 ]
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun recursiveScriptedVariable_direct_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.1")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt") {
            """
            ${warning(m1)}@a${warningEnd()} = @[ a ]
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.navigateTo.recursions.name")
        assertTrue(myFixture.getAllQuickFixes().any { it.text == fixName })
    }

    @Test
    fun recursiveScriptedVariable_indirect_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.1")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt") {
            """
            ${warning(m1)}@a${warningEnd()} = @[ b ]
            ${warning(m1)}@b${warningEnd()} = @[ a ]
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.navigateTo.recursions.name")
        assertTrue(myFixture.getAllQuickFixes().any { it.text == fixName })
    }

    @Test
    fun recursiveScriptedTrigger_direct_reportsWarning() {
        val m3 = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.2")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/00_triggers.txt")
        myFixture.configureByText("00_triggers.txt") {
            """
            ${warning(m3)}trigger_a${warningEnd()} = {
                trigger_a = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun recursiveScriptedTrigger_indirect_reportsWarning() {
        val m2 = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.2")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/00_triggers.txt")
        myFixture.configureByText("00_triggers.txt") {
            """
            ${warning(m2)}trigger_a${warningEnd()} = {
                trigger_b = yes
            }
            ${warning(m2)}trigger_b${warningEnd()} = {
                trigger_a = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun recursiveScriptedEffect_direct_reportsWarning() {
        val m3 = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.3")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            ${warning(m3)}effect_a${warningEnd()} = {
                effect_a = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun recursiveScriptedEffect_indirect_reportsWarning() {
        val m2 = ChronicleInspectionBundle.message("script.unsupportedRecursion.desc.3")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            ${warning(m2)}effect_a${warningEnd()} = {
                effect_b = yes
            }
            ${warning(m2)}effect_b${warningEnd()} = {
                effect_a = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun checkDefinition_withPropertyKeyPredicate_detectsIndirectTriggerRecursion() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/00_triggers.txt")
        val file = myFixture.configureByText(
            "00_triggers.txt",
            """
            trigger_a = {
                trigger_b = yes
            }
            trigger_b = {
                trigger_a = yes
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val triggerA = file.findElementAt(file.text.indexOf("trigger_a"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val recursions = mutableListOf<PsiElement>()
        val recursive = ParadoxRecursionManager.checkDefinition(triggerA, recursions) { _, re -> re is ParadoxScriptPropertyKey }
        assertTrue(recursive)
        assertEquals(1, recursions.size)
    }
}
