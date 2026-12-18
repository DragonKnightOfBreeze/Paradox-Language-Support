package icu.windea.pls.script.structureView

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 脚本结构视图模型与树节点测试。
 *
 * @see ParadoxScriptStructureViewModel
 * @see ParadoxScriptFileTreeElement
 * @see ParadoxScriptScriptedVariableTreeElement
 * @see ParadoxScriptPropertyTreeElement
 * @see ParadoxScriptValueTreeElement
 * @see ParadoxScriptNormalConditionalBlockTreeElement
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptStructureViewTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun structureView_buildsHierarchyForVariablesPropertiesBlocksAndConditionals() {
        myFixture.configureByText(
            "structure_view.test.txt",
            """
            @my_var = 10
            my_block = {
                nested_prop = yes
                [[PARAM]
                    cond_prop = 2
                ]
                direct_item
            }
            """.trimIndent(),
        )
        myFixture.testStructureView { svc ->
            val root = svc.treeModel.root
            val topTexts = root.children.map { (it as StructureViewTreeElement).presentation.presentableText }
            Assert.assertEquals(listOf("@my_var", "my_block"), topTexts)

            val blockNode = root.children[1] as StructureViewTreeElement
            val blockChildren = blockNode.children.map { it.presentation.presentableText }
            Assert.assertEquals(listOf("nested_prop", "[[PARAM]...]", "direct_item"), blockChildren)

            val condNode = blockNode.children[1] as StructureViewTreeElement
            val condChildren = condNode.children.map { it.presentation.presentableText }
            Assert.assertEquals(listOf("cond_prop"), condChildren)
        }
    }

    @Test
    fun structureView_variablesFilter_excludesScriptedVariables() {
        myFixture.configureByText(
            "structure_filter.test.txt",
            """
            @my_var = 10
            my_prop = yes
            """.trimIndent(),
        )
        myFixture.testStructureView { svc ->
            val root = svc.treeModel.root
            val varNode = root.children.first { it.presentation.presentableText == "@my_var" }
            val propNode = root.children.first { it.presentation.presentableText == "my_prop" }
            Assert.assertFalse(ParadoxScriptStructureFilters.VariablesFilter.isVisible(varNode))
            Assert.assertTrue(ParadoxScriptStructureFilters.VariablesFilter.isVisible(propNode))
            Assert.assertFalse(ParadoxScriptStructureFilters.PropertiesFilter.isVisible(propNode))
        }
    }
}
