package icu.windea.pls.lang.inspections.script.common

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.executeWriteCommand
import icu.windea.pls.core.fixes.DeleteStringByElementTypeFix
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptElementTypes
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see UnsupportedParameterInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnsupportedParameterInspectionTest : BasePlatformTestCase(), ChronicleTestScope {

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(UnsupportedParameterInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun normalFile() {
        val tag = ChronicleInspectionBundle.message("script.unsupportedParameter.desc.1").toWarningTag()

        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        myFixture.configureByText("test.txt", "key = ${tag.start}\$PARAM$${tag.end}")
        myFixture.checkHighlighting()
    }

    @Test
    fun normalFile_withDefaultValue() {
        val tag = ChronicleInspectionBundle.message("script.unsupportedParameter.desc.1").toWarningTag()

        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        myFixture.configureByText("test.txt", "key = ${tag.start}\$PARAM|0$${tag.end}")
        myFixture.checkHighlighting()

        // 普通文件仅报 desc.1，不应提供删除默认值的 QuickFix
        val fixName = ChronicleInspectionBundle.message("script.unsupportedParameter.fix.1.name")
        assertTrue(myFixture.getAllQuickFixes().none { it.text == fixName })
    }

    @Test
    fun normalFile_condition() {
        val tag = ChronicleInspectionBundle.message("script.unsupportedParameter.desc.2").toWarningTag()

        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        myFixture.configureByText("test.txt", "[[${tag.start}PARAM${tag.end}] text ]")
        myFixture.checkHighlighting()
    }

    @Test
    fun inlineScriptFile() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test.txt")
        myFixture.configureByText("test.txt", "key = \$PARAM$")
        myFixture.checkHighlighting()
    }

    @Test
    fun inlineScriptFile_withDefaultValue() {
        val tag = ChronicleInspectionBundle.message("script.unsupportedParameter.desc.3").toWarningTag()

        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test.txt")
        myFixture.configureByText("test.txt", "key = ${tag.start}\$PARAM|0$${tag.end}")
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("script.unsupportedParameter.fix.1.name")
        val fix = myFixture.getAllQuickFixes().find { it.text == fixName }
        assertNotNull(fix)
        myFixture.launchAction(fix!!)
        myFixture.checkResult("key = \$PARAM$")
    }

    @Test
    fun inlineScriptFile_withPipeOnly_noWarningAndFixBoundaries() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test.txt")
        myFixture.configureByText("test.txt", "key = \$PA<caret>RAM|$")
        // 仅含 `|` 且无 `normal_parameter_argument` 时 `defaultValue == null`，不会触发 `desc.3`
        myFixture.checkHighlighting()

        val parameter = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptParameter>()!!
        // 反转起止元素（`end.startOffset < e1.startOffset`）应安全早退
        val reversedFix = DeleteStringByElementTypeFix(parameter, "Reversed", ParadoxScriptElementTypes.PARAMETER_END, ParadoxScriptElementTypes.PIPE, endInclusive = false)
        executeWriteCommand(project, "Reversed Delete", makeWritable = myFixture.file) {
            reversedFix.invoke(project, myFixture.file, myFixture.editor, parameter, parameter)
        }
        myFixture.checkResult("key = \$PARAM|$")

        // `endInclusive = false` 且 `end == e1` 时仅删除 `|`，保留结尾 `$`
        val fix = DeleteStringByElementTypeFix(parameter, "Delete Default", ParadoxScriptElementTypes.PIPE, ParadoxScriptElementTypes.PARAMETER_END, endInclusive = false)
        executeWriteCommand(project, "Delete Default", makeWritable = myFixture.file) {
            fix.invoke(project, myFixture.file, myFixture.editor, parameter, parameter)
        }
        myFixture.checkResult("key = \$PARAM$")
    }
}
