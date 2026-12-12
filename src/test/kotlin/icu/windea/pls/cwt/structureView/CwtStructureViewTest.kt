package icu.windea.pls.cwt.structureView

import com.intellij.ide.structureView.StructureViewTreeElement
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CWT 结构视图模型与树节点测试。
 *
 * @see CwtStructureViewModel
 * @see CwtFileTreeElement
 * @see CwtPropertyTreeElement
 * @see CwtValueTreeElement
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtStructureViewTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun structureView_buildsHierarchyForPropertiesBlocksAndDirectValues() {
        myFixture.configureByText(
            "structure_view.test.cwt",
            """
            root_block = {
                child_prop = 1
                direct_value
            }
            top_value
            """.trimIndent(),
        )
        myFixture.testStructureView { svc ->
            val root = svc.treeModel.root
            val topChildren = root.children.map { (it as StructureViewTreeElement).presentation.presentableText }
            Assert.assertEquals(listOf("root_block", "top_value"), topChildren)

            val blockNode = root.children[0] as StructureViewTreeElement
            val blockChildren = blockNode.children.map { it.presentation.presentableText }
            Assert.assertEquals(listOf("child_prop", "direct_value"), blockChildren)
        }
    }
}
