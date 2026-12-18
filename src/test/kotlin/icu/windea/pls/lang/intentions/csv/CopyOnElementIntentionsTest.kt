package icu.windea.pls.lang.intentions.csv

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.datatransfer.DataFlavor

/**
 * @see CopyDefinitionNameIntention
 * @see CopyDefinitionPresentableNameIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopyOnElementIntentionsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/intentions_copy")
        markConfigDirectory("features/intentions_copy/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/copy_targets/csv_copy_targets.test.txt")
        myFixture.configureByText("csv_copy_targets.test.txt", "alpha_target = { is_s1 = yes }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/csv_copy_l_english.test.yml")
        myFixture.configureByText(
            "csv_copy_l_english.test.yml",
            """
            l_english:
             alpha_target: "Alpha Display"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testCopyDefinitionNameAndPresentableNameInCsv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_csv/csv_copy.test.csv")
        myFixture.configureByText(
            "csv_copy.test.csv",
            """
            id;target_ref
            row_1;<caret>alpha_target
            """.trimIndent()
        )

        val copyNameText = ChronicleIntentionBundle.message("intention.copyDefinitionName")
        val copyName = myFixture.availableIntentions.first { it.text == copyNameText }
        myFixture.launchAction(copyName)
        Assert.assertEquals("alpha_target", CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor))

        val copyPresentableText = ChronicleIntentionBundle.message("intention.copyDefinitionPresentableName")
        val copyPresentable = myFixture.availableIntentions.first { it.text == copyPresentableText }
        myFixture.launchAction(copyPresentable)
        Assert.assertEquals("Alpha Display", CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor))
    }
}
