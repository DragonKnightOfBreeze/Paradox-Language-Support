package icu.windea.pls.localisation.editor

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 本地化智能回车处理器测试。
 *
 * @see ParadoxLocalisationSmartEnterProcessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationSmartEnterProcessorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun smartEnter_normalLocale_insertsColonZeroAndQuotes() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/smart_enter_l_english.yml")
        myFixture.configureByText(
            "smart_enter_l_english.yml",
            """
            l_english:
             my_key<caret>
            """.trimIndent(),
        )
        myFixture.performEditorAction("EditorCompleteStatement")
        myFixture.checkResult(
            """
            l_english:
             my_key:0 "<caret>"
            """.trimIndent(),
        )
    }

    @Test
    fun smartEnter_syncedLocale_insertsColonAndQuotes() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation_synced/smart_enter_l_default.yml")
        myFixture.configureByText(
            "smart_enter_l_default.yml",
            """
            l_default:
             my_key<caret>
            """.trimIndent(),
        )
        myFixture.performEditorAction("EditorCompleteStatement")
        myFixture.checkResult(
            """
            l_default:
             my_key: "<caret>"
            """.trimIndent(),
        )
    }

    @Test
    fun smartEnter_notAtLineEnd_doesNothing() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/smart_enter_not_eol_l_english.yml")
        myFixture.configureByText(
            "smart_enter_not_eol_l_english.yml",
            """
            l_english:
             my_key<caret> :0 "value"
            """.trimIndent(),
        )
        val processor = ParadoxLocalisationSmartEnterProcessor()
        val fixer = ParadoxLocalisationSmartEnterProcessor.AfterLocalisationKeyFixer()
        val element = myFixture.file.findElementAt(myFixture.caretOffset - 1)!!
        WriteCommandAction.runWriteCommandAction(project) {
            fixer.apply(myFixture.editor, processor, element)
        }
        myFixture.checkResult(
            """
            l_english:
             my_key<caret> :0 "value"
            """.trimIndent(),
        )
    }
}
