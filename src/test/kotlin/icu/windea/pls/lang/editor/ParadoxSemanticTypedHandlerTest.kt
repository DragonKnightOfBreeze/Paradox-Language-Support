package icu.windea.pls.lang.editor

import com.intellij.testFramework.IndexingTestUtil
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
 * @see ParadoxSemanticTypedHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSemanticTypedHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/editor")
        markConfigDirectory("features/editor/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Script Completion

    @Test
    fun typeLeftParen_inScriptScopeExpression_insertsRightParen() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_eff = {
                scope_prop = "root.test_scope<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.type('(')
        myFixture.checkResult(
            """
            test_eff = {
                scope_prop = "root.test_scope(<caret>)"
            }
            """.trimIndent(),
        )
    }

    @Test
    fun typeMarkers_inNameFormatExpression_insertsMatchingMarkers() {
        markFileInfo(ParadoxGameType.Stellaris, "common/name_formats/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            fmt_a = {
                format = "{<caret>}"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.type('<')
        myFixture.checkResult(
            """
            fmt_a = {
                format = "{<<caret>>}"
            }
            """.trimIndent(),
        )
    }

    @Test
    fun typeMarkers_inQuotedStringExpression_insertsMatchingMarkers() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_eff = {
                plain_prop = "<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.type('[')
        myFixture.checkResult(
            """
            test_eff = {
                plain_prop = "[<caret>]"
            }
            """.trimIndent(),
        )
    }

    // endregion

    // region Localisation & Unsupported Files

    @Test
    fun typeLeftParen_inLocalisationCommandExpression_insertsRightParen() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             KEY:0 "[Root.test_loc_scope<caret>.GetName]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.type('(')
        myFixture.checkResult(
            """
            l_english:
             KEY:0 "[Root.test_loc_scope(<caret>).GetName]"
            """.trimIndent(),
        )
    }

    @Test
    fun typeLeftParen_inCsvFile_doesNotAutoInsert() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.csv")
        myFixture.configureByText(
            "test.csv",
            """
            id;desc
            a;"<caret>"
            """.trimIndent(),
        )

        myFixture.type('(')
        myFixture.checkResult(
            """
            id;desc
            a;"(<caret>"
            """.trimIndent(),
        )
    }

    // endregion
}
