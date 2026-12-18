package icu.windea.pls.lang.codeInsight.highlighting

import com.intellij.codeInsight.highlighting.ReadWriteAccessDetector.Access
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxReadWriteAccessDetector
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxReadWriteAccessDetectorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val detector = ParadoxReadWriteAccessDetector()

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
    fun dynamicValue_distinguishesWriteAndReadAccess() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            my_def = {
                set_flag = <caret>flag_a
                has_flag = flag_a
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val writeExpr = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val readOffset = myFixture.file.text.lastIndexOf("flag_a")
        val readExpr = myFixture.file.findElementAt(readOffset)?.parentOfType<ParadoxScriptStringExpressionElement>()!!

        val resolved = writeExpr.reference?.resolve()!!
        assertTrue(detector.isReadWriteAccessible(resolved))
        assertTrue(detector.isDeclarationWriteAccess(resolved))
        assertEquals(Access.Write, detector.getExpressionAccess(writeExpr))
        assertEquals(Access.Read, detector.getExpressionAccess(readExpr))
        assertEquals(Access.Write, detector.getReferenceAccess(resolved, writeExpr.reference!!))
        assertEquals(Access.Read, detector.getReferenceAccess(resolved, readExpr.reference!!))
    }

    @Test
    fun complexEnumValue_distinguishesWriteAndReadAccess() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/enums.txt")
        myFixture.configureByText("enums.txt", "custom_<caret>val")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val writeExpr = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            my_def = {
                complex_ref = <caret>custom_val
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val readExpr = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val resolved = readExpr.reference?.resolve()!!

        assertTrue(detector.isReadWriteAccessible(resolved))
        assertEquals(Access.Write, detector.getExpressionAccess(writeExpr))
        assertEquals(Access.Read, detector.getExpressionAccess(readExpr))
    }

    @Test
    fun nonLightElement_isNotAccessibleAndDefaultsToReadWrite() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText("defs.txt", "<caret>my_def = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        assertFalse(detector.isReadWriteAccessible(property))
        assertFalse(detector.isDeclarationWriteAccess(property))
        assertEquals(Access.ReadWrite, detector.getExpressionAccess(property))
    }
}
