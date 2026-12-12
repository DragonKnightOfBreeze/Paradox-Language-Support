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
 * @see ParadoxCallerHierarchyTreeStructure
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCallerHierarchyTreeStructureTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldShowDefinitions = true
    private var oldShowLocalisations = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val hierarchy = ChronicleSettings.getInstance().state.hierarchy
        oldShowDefinitions = hierarchy.showDefinitionsInCallHierarchy
        oldShowLocalisations = hierarchy.showLocalisationsInCallHierarchy
        hierarchy.showDefinitionsInCallHierarchy = true
        hierarchy.showLocalisationsInCallHierarchy = true
    }

    @After
    fun doTearDown() {
        val hierarchy = ChronicleSettings.getInstance().state.hierarchy
        hierarchy.showDefinitionsInCallHierarchy = oldShowDefinitions
        hierarchy.showLocalisationsInCallHierarchy = oldShowLocalisations
        clearIntegrationTest()
    }

    // region Scripted Variable Callers

    @Test
    fun buildChildren_forScriptedVariable_collectsDefinitionAndLocalisationCallers() {
        // 本地化中只能引用全局封装变量，因此封装变量需要声明在对应目录下
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val varFile = myFixture.configureByText("00_vars.txt", "@caller_sv = 1")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText(
            "00_items.txt",
            """
            caller_item = {
                hp = @caller_sv
                hp = @caller_sv
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n caller_loc: \"${'$'}@caller_sv${'$'}\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sv = varFile.findElementAt(varFile.text.indexOf("@caller_sv"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val base = ParadoxCallHierarchyNodeDescriptor(project, null, sv, true, false)
        val tree = ParadoxCallerHierarchyTreeStructure(project, base, null)
        val children = tree.getChildElements(base).map { it as ParadoxCallHierarchyNodeDescriptor }

        val defCaller = children.single { it.psiElement is ParadoxScriptProperty }
        assertEquals("caller_item", (defCaller.psiElement as ParadoxScriptProperty).name)
        assertEquals(2, defCaller.usageCount)

        val locCaller = children.single { it.psiElement is ParadoxLocalisationProperty }
        assertEquals("caller_loc", (locCaller.psiElement as ParadoxLocalisationProperty).name)
    }

    // endregion

    // region Definition and Localisation Callers

    @Test
    fun buildChildren_forDefinitionAndLocalisation_respectsSettings() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            target_item = { hp = 1 }
            user_item = {
                target = target_item
                loc_ref = base_loc
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_test_l_english.yml",
            """
            l_english:
             base_loc: "Base"
             ref_loc: "${'$'}base_loc${'$'}"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val targetDef = scriptFile.findElementAt(scriptFile.text.indexOf("target_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defBase = ParadoxCallHierarchyNodeDescriptor(project, null, targetDef, true, false)
        val defTree = ParadoxCallerHierarchyTreeStructure(project, defBase, targetDef.definitionInfo)
        val defCallers = defTree.getChildElements(defBase).map { (it as ParadoxCallHierarchyNodeDescriptor).psiElement }
        assertEquals(1, defCallers.size)
        assertEquals("user_item", (defCallers.single() as ParadoxScriptProperty).name)

        val baseLoc = locFile.findElementAt(locFile.text.indexOf("base_loc"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val locBase = ParadoxCallHierarchyNodeDescriptor(project, null, baseLoc, true, false)
        val locTree = ParadoxCallerHierarchyTreeStructure(project, locBase, null)
        val locCallers = locTree.getChildElements(locBase).map { (it as ParadoxCallHierarchyNodeDescriptor).psiElement }
        assertEquals(2, locCallers.size)

        ChronicleSettings.getInstance().state.hierarchy.showLocalisationsInCallHierarchy = false
        // 子节点会被缓存在描述符上，因此变更设置后需要重新构建层级树
        val filteredBase = ParadoxCallHierarchyNodeDescriptor(project, null, baseLoc, true, false)
        val filteredTree = ParadoxCallerHierarchyTreeStructure(project, filteredBase, null)
        val filteredLocCallers = filteredTree.getChildElements(filteredBase).map { (it as ParadoxCallHierarchyNodeDescriptor).psiElement }
        assertEquals(1, filteredLocCallers.size)
        assertTrue(filteredLocCallers.single() is ParadoxScriptProperty)
    }

    // endregion
}
