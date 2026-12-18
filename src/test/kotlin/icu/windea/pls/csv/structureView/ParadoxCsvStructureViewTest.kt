package icu.windea.pls.csv.structureView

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
 * CSV 结构视图模型与树节点测试。
 *
 * @see ParadoxCsvStructureViewModel
 * @see ParadoxCsvFileTreeElement
 * @see ParadoxCsvHeaderTreeElement
 * @see ParadoxCsvRowTreeElement
 * @see ParadoxCsvColumnTreeElement
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvStructureViewTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun structureView_buildsHeaderRowsAndColumnsHierarchy() {
        myFixture.configureByText(
            "structure_view.test.csv",
            """
            name;count
            alpha;10
            """.trimIndent(),
        )
        myFixture.testStructureView { svc ->
            val root = svc.treeModel.root
            Assert.assertEquals(2, root.children.size)

            val headerNode = root.children[0] as StructureViewTreeElement
            val headerColumns = headerNode.children.map { (it as StructureViewTreeElement).presentation.presentableText }
            Assert.assertEquals(listOf("name", "count"), headerColumns)

            val rowNode = root.children[1] as StructureViewTreeElement
            val rowColumns = rowNode.children.map { it.presentation.presentableText }
            Assert.assertEquals(listOf("alpha", "10"), rowColumns)
        }
    }
}
