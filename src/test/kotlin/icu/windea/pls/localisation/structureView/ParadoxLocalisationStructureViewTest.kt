package icu.windea.pls.localisation.structureView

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
 * 本地化结构视图模型与树节点测试。
 *
 * @see ParadoxLocalisationStructureViewModel
 * @see ParadoxLocalisationFileTreeElement
 * @see ParadoxLocalisationPropertyListTreeElement
 * @see ParadoxLocalisationPropertyTreeElement
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationStructureViewTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun structureView_buildsLocalePropertyListAndPropertyNodes() {
        myFixture.configureByText(
            "structure_view_l_english.test.yml",
            """
            l_english:
             entry_alpha:0 "Alpha"
             entry_beta:0 "Beta"
            """.trimIndent(),
        )
        myFixture.testStructureView { svc ->
            val root = svc.treeModel.root
            val localeNodes = root.children.map { (it as StructureViewTreeElement).presentation.presentableText }
            Assert.assertEquals(listOf("l_english"), localeNodes)

            val listNode = root.children[0] as StructureViewTreeElement
            val entryTexts = listNode.children.map { it.presentation.presentableText }
            Assert.assertEquals(listOf("entry_alpha", "entry_beta"), entryTexts)
        }
    }
}
