package icu.windea.pls.lang.codeInsight.color

import com.intellij.openapi.command.WriteCommandAction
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
import java.awt.Color

/**
 * @see ParadoxElementColorProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxElementColorProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxElementColorProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Script Color Fields

    @Test
    fun colorField_rgb_getAndSetColor() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_colors/colors.txt")
        myFixture.configureByText(
            "colors.txt",
            """
            color_def = {
                color_field_prop = <caret>rgb { 255 0 0 }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val token = myFixture.findElementAtCaret()!!
        assertEquals(Color(255, 0, 0), provider.getColorFrom(token))

        WriteCommandAction.runWriteCommandAction(project) {
            provider.setColorTo(token, Color(10, 20, 30))
        }
        myFixture.checkResult(
            """
            color_def = {
                color_field_prop = rgb { 10 20 30 }
            }
            """.trimIndent(),
        )
    }

    @Test
    fun colorField_hsv_and_hsv360_getAndSetColor() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_colors/colors.txt")
        myFixture.configureByText(
            "colors.txt",
            """
            color_def = {
                color_field_prop = <caret>hsv { 0.0 1.0 1.0 }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hsvToken = myFixture.findElementAtCaret()!!
        assertEquals(Color(255, 0, 0), provider.getColorFrom(hsvToken))

        WriteCommandAction.runWriteCommandAction(project) {
            provider.setColorTo(hsvToken, Color(0, 255, 0))
        }
        val updatedHsvToken = myFixture.file.findElementAt(myFixture.file.text.indexOf("hsv"))!!
        val updatedHsvColor = provider.getColorFrom(updatedHsvToken)!!
        assertTrue(updatedHsvColor.red <= 1 && updatedHsvColor.green == 255 && updatedHsvColor.blue == 0)

        myFixture.configureByText(
            "colors2.txt",
            """
            color_def = {
                color_field_prop = <caret>hsv360 { 240 100 100 }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hsv360Token = myFixture.findElementAtCaret()!!
        assertEquals(Color(0, 0, 255), provider.getColorFrom(hsv360Token))

        WriteCommandAction.runWriteCommandAction(project) {
            provider.setColorTo(hsv360Token, Color(255, 0, 0))
        }
        val updatedHsv360Token = myFixture.file.findElementAt(myFixture.file.text.indexOf("hsv360"))!!
        assertEquals(Color(255, 0, 0), provider.getColorFrom(updatedHsv360Token))
    }

    // endregion

    // region CWT Configured Colors

    @Test
    fun cwtConfiguredColorBlock_rgb_getAndSetColor() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_colors/colors.txt")
        myFixture.configureByText(
            "colors.txt",
            """
            color_def = {
                block_rgb = <caret>{ 10 20 30 }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val token = myFixture.findElementAtCaret()!!
        assertEquals(Color(10, 20, 30), provider.getColorFrom(token))

        WriteCommandAction.runWriteCommandAction(project) {
            provider.setColorTo(token, Color(40, 50, 60))
        }
        myFixture.checkResult(
            """
            color_def = {
                block_rgb = { 40 50 60 }
            }
            """.trimIndent(),
        )
    }

    @Test
    fun cwtConfiguredColorHex_getAndSetColor() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_colors/colors.txt")
        myFixture.configureByText(
            "colors.txt",
            """
            color_def = {
                hex_prop = <caret>0x112233
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val token = myFixture.findElementAtCaret()!!
        assertEquals(Color(0x11, 0x22, 0x33), provider.getColorFrom(token))

        WriteCommandAction.runWriteCommandAction(project) {
            provider.setColorTo(token, Color(0x44, 0x55, 0x66))
        }
        myFixture.checkResult(
            """
            color_def = {
                hex_prop = 0x445566
            }
            """.trimIndent(),
        )
    }

    // endregion
}
