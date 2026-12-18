package icu.windea.pls.lang.codeInsight

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionDeclarationRangeHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionDeclarationRangeHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val handler = ParadoxDefinitionDeclarationRangeHandler()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getDeclarationRange_blockDefinition_includesOpeningBrace() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            <caret>my_def = {
                is_special = yes
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        val range = handler.getDeclarationRange(property)

        assertNotNull(range)
        assertEquals("my_def = {", range!!.substring(myFixture.file.text))
    }

    @Test
    fun getDeclarationRange_nonBlockDefinition_endsBeforeValue() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scalar_defs/scalar.txt")
        myFixture.configureByText("scalar.txt", "<caret>flag_def = yes")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        val range = handler.getDeclarationRange(property)

        assertNotNull(range)
        assertEquals("flag_def = ", range!!.substring(myFixture.file.text))
    }

    @Test
    fun getDeclarationRange_nonDefinitionProperty_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            my_def = {
                <caret>is_special = yes
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val innerProperty = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        assertNull(handler.getDeclarationRange(innerProperty))
    }
}
