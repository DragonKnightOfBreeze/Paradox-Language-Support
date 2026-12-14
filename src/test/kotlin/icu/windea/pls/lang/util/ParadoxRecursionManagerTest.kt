package icu.windea.pls.lang.util

import com.intellij.psi.PsiElement
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxRecursionManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxRecursionManagerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Scripted Variable Recursion

    @Test
    fun checkScriptedVariable_detectsDirectAndIndirectRecursionAndSkipsAcyclic() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val file = myFixture.configureByText(
            "00_vars.txt",
            """
            @leaf = 1
            @acyclic = @[ leaf ]
            @self = @[ self ]
            @cycle_a = @[ cycle_b ]
            @cycle_b = @[ cycle_a ]
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val leaf = file.findElementAt(file.text.indexOf("@leaf"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val acyclic = file.findElementAt(file.text.indexOf("@acyclic"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val self = file.findElementAt(file.text.indexOf("@self"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val cycleA = file.findElementAt(file.text.indexOf("@cycle_a"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!

        assertFalse(ParadoxRecursionManager.checkScriptedVariable(leaf))
        assertFalse(ParadoxRecursionManager.checkScriptedVariable(acyclic))

        val selfRecursions = mutableListOf<PsiElement>()
        assertTrue(ParadoxRecursionManager.checkScriptedVariable(self, selfRecursions))
        assertEquals(1, selfRecursions.size)

        val indirectRecursions = mutableListOf<PsiElement>()
        assertTrue(ParadoxRecursionManager.checkScriptedVariable(cycleA, indirectRecursions))
        assertEquals(1, indirectRecursions.size)
    }

    // endregion

    // region Definition Recursion

    @Test
    fun checkDefinition_detectsRecursionAndRespectsPredicate() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            leaf_item = { hp = 1 }
            acyclic_item = { target = leaf_item }
            cycle_item_1 = { target = cycle_item_2 }
            cycle_item_2 = { target = cycle_item_1 }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val acyclic = file.findElementAt(file.text.indexOf("acyclic_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val cycle1 = file.findElementAt(file.text.indexOf("cycle_item_1"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        assertFalse(ParadoxRecursionManager.checkDefinition(acyclic))

        val recursions = mutableListOf<PsiElement>()
        assertTrue(ParadoxRecursionManager.checkDefinition(cycle1, recursions))
        assertEquals(1, recursions.size)

        assertFalse(ParadoxRecursionManager.checkDefinition(cycle1) { _, _ -> false })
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

    // endregion

    // region Localisation Recursion

    @Test
    fun checkLocalisation_detectsDirectAndIndirectRecursionAndSkipsAcyclic() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val file = myFixture.configureByText(
            "00_test_l_english.yml",
            $$"""
            l_english:
             leaf_loc: "Leaf"
             acyclic_loc: "$leaf_loc$"
             self_loc: "$self_loc$"
             cycle_loc_a: "$cycle_loc_b$"
             cycle_loc_b: "$cycle_loc_a$"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val acyclic = file.findElementAt(file.text.indexOf("acyclic_loc"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val self = file.findElementAt(file.text.indexOf("self_loc"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val cycleA = file.findElementAt(file.text.indexOf("cycle_loc_a"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        assertFalse(ParadoxRecursionManager.checkLocalisation(acyclic))

        val selfRecursions = mutableListOf<PsiElement>()
        assertTrue(ParadoxRecursionManager.checkLocalisation(self, selfRecursions))
        assertEquals(1, selfRecursions.size)

        val indirectRecursions = mutableListOf<PsiElement>()
        assertTrue(ParadoxRecursionManager.checkLocalisation(cycleA, indirectRecursions))
        assertEquals(1, indirectRecursions.size)
    }

    // endregion
}
