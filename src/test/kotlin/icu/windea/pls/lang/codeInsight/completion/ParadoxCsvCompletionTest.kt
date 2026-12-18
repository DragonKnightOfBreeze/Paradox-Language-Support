package icu.windea.pls.lang.codeInsight.completion

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.codeInsight.completion.csv.ParadoxCsvCompletionContributor
import icu.windea.pls.lang.codeInsight.completion.csv.ParadoxCsvExpressionCompletionProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * CSV 语言代码补全测试。
 *
 * @see ParadoxCsvCompletionContributor
 * @see ParadoxCsvExpressionCompletionProvider
 * @see ParadoxCompletionManager.addColumnCompletions
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvCompletionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/completion")
        markConfigDirectory("features/completion/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Header Column Completion

    @Test
    fun headerColumn_keyRowType_completesUnusedColumns() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_key_header.csv")
        myFixture.configureByText("00_key_header.csv", "id;<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertSameElements(strings, "kind", "item_ref")
    }

    @Test
    fun headerColumn_indexRowType_completesColumnAtCurrentIndex() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv_indexed/00_index_header.csv")
        myFixture.configureByText("00_index_header.csv", "id;k<caret>;item_ref")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult("id;kind<caret>;item_ref")
    }

    // endregion

    // region Data Column Completion

    @Test
    fun dataColumn_keyRowType_completesEnumAndDefinitionReferences() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_csv_items.txt")
        myFixture.configureByText("00_csv_items.txt", "csv_item_alpha = {}\ncsv_item_beta = {}")

        // Enum column completion
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_data_enum.csv")
        myFixture.configureByText(
            "00_data_enum.csv",
            """
            id;kind;item_ref
            row_1;<caret>;csv_item_alpha
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val enumStrings = myFixture.lookupElementStrings.orEmpty()
        assertSameElements(enumStrings, "alpha", "beta")

        // Definition reference column completion
        myFixture.configureByText(
            "01_data_def.csv",
            """
            id;kind;item_ref
            row_1;alpha;csv_item_<caret>
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val defStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(defStrings, "csv_item_alpha", "csv_item_beta")
    }

    @Test
    fun dataColumn_indexRowType_completesByColumnIndex() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv_indexed/00_index_data.csv")
        myFixture.configureByText(
            "00_index_data.csv",
            """
            col_0;col_1;col_2
            row_1;<caret>;target
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertSameElements(strings, "alpha", "beta")
    }

    // endregion
}
