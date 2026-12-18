package icu.windea.pls.lang.hierarchy.call

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxCalleeHierarchyTreeStructure
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCalleeHierarchyTreeStructureTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldShowSv = true
    private var oldShowDefs = true
    private var oldShowLocs = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val hierarchy = ChronicleSettings.getInstance().state.hierarchy
        oldShowSv = hierarchy.showScriptedVariablesInCallHierarchy
        oldShowDefs = hierarchy.showDefinitionsInCallHierarchy
        oldShowLocs = hierarchy.showLocalisationsInCallHierarchy
        hierarchy.showScriptedVariablesInCallHierarchy = true
        hierarchy.showDefinitionsInCallHierarchy = true
        hierarchy.showLocalisationsInCallHierarchy = true
    }

    @After
    fun doTearDown() {
        val hierarchy = ChronicleSettings.getInstance().state.hierarchy
        hierarchy.showScriptedVariablesInCallHierarchy = oldShowSv
        hierarchy.showDefinitionsInCallHierarchy = oldShowDefs
        hierarchy.showLocalisationsInCallHierarchy = oldShowLocs
        clearIntegrationTest()
    }

    @Test
    fun buildChildren_forDefinition_collectsScriptedVariablesDefinitionsAndLocalisations() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@callee_sv = 3")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            callee_target = { hp = 1 }
            caller_def = {
                hp = @callee_sv
                target = callee_target
                loc_ref = callee_loc
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n callee_loc: \"Callee\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val callerDef = scriptFile.findElementAt(scriptFile.text.indexOf("caller_def"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val base = ParadoxCallHierarchyNodeDescriptor(project, null, callerDef, true, false)
        val tree = ParadoxCalleeHierarchyTreeStructure(project, base, callerDef.definitionInfo)
        val callees = tree.getChildElements(base).map { (it as ParadoxCallHierarchyNodeDescriptor).psiElement }

        assertTrue(callees.any { it is ParadoxScriptScriptedVariable && it.name == "callee_sv" })
        assertTrue(callees.any { it is ParadoxScriptProperty && it.name == "callee_target" })
        assertTrue(callees.any { it is ParadoxLocalisationProperty && it.name == "callee_loc" })
    }

    @Test
    fun buildChildren_forLocalisation_collectsScriptedVariableAndLocalisationCallees() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@loc_sv = 7")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_test_l_english.yml",
            """
            l_english:
             outer_loc: "Value ${'$'}@loc_sv${'$'} and ${'$'}inner_loc${'$'}"
             inner_loc: "Inner"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val outerLoc = locFile.findElementAt(locFile.text.indexOf("outer_loc"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val base = ParadoxCallHierarchyNodeDescriptor(project, null, outerLoc, true, false)
        val tree = ParadoxCalleeHierarchyTreeStructure(project, base, null)
        val callees = tree.getChildElements(base).map { (it as ParadoxCallHierarchyNodeDescriptor).psiElement }

        assertTrue(callees.any { it is ParadoxScriptScriptedVariable && it.name == "loc_sv" })
        assertTrue(callees.any { it is ParadoxLocalisationProperty && it.name == "inner_loc" })

        ChronicleSettings.getInstance().state.hierarchy.showScriptedVariablesInCallHierarchy = false
        // 子节点会被缓存在描述符上，因此变更设置后需要重新构建层级树
        val filteredBase = ParadoxCallHierarchyNodeDescriptor(project, null, outerLoc, true, false)
        val filteredTree = ParadoxCalleeHierarchyTreeStructure(project, filteredBase, null)
        val filtered = filteredTree.getChildElements(filteredBase).map { (it as ParadoxCallHierarchyNodeDescriptor).psiElement }
        assertFalse(filtered.any { it is ParadoxScriptScriptedVariable })
        assertTrue(filtered.any { it is ParadoxLocalisationProperty && it.name == "inner_loc" })
    }
}
