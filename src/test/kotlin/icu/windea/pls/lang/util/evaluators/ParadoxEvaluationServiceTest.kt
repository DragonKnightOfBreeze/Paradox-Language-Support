package icu.windea.pls.lang.util.evaluators

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptInlineMath
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxEvaluationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxEvaluationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun isEvaluableForInlineMath_validAndEmptyMath() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val file = myFixture.configureByText(
            "test.txt",
            """
            valid = @[ 1 + 2 ]
            empty = @[ ]
            """.trimIndent()
        )
        val maths = file.children.flatMap { it.children.toList() }
            .flatMap { ch ->
                val list = mutableListOf<ParadoxScriptInlineMath>()
                ch.accept(object : com.intellij.psi.PsiRecursiveElementWalkingVisitor() {
                    override fun visitElement(element: com.intellij.psi.PsiElement) {
                        if (element is ParadoxScriptInlineMath) list += element
                        super.visitElement(element)
                    }
                })
                list
            }
        assertEquals(2, maths.size)
        assertTrue(ParadoxEvaluationService.isEvaluableForInlineMath(maths[0]))
        assertFalse(ParadoxEvaluationService.isEvaluableForInlineMath(maths[1]))
    }

    @Test
    fun isEvaluableForDefineAndArrayDefineReference_scriptAndLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val scriptFile = myFixture.configureByText(
            "test.txt",
            """
            @sv = 1
            a = "define:NTest|KEY"
            b = "define:NTest|ARR|0"
            c = "plain_text"
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_test_l_english.yml",
            $$"""
            l_english:
             k: "[$NTest|KEY$] [$NTest|ARR|1$] [Root.GetName] [define:NTest|SPLIT]"
            """.trimIndent()
        )

        val defStr = scriptFile.findElementAt(scriptFile.text.indexOf("define:NTest|KEY"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val arrStr = scriptFile.findElementAt(scriptFile.text.indexOf("define:NTest|ARR|0"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val plainStr = scriptFile.findElementAt(scriptFile.text.indexOf("plain_text"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val propKey = scriptFile.findElementAt(scriptFile.text.indexOf("a ="))!!.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!

        val cmdDef = locFile.findElementAt(locFile.text.indexOf($$"$NTest|KEY$"))!!.parentOfType<ParadoxLocalisationCommandText>(withSelf = true)!!
        val cmdArr = locFile.findElementAt(locFile.text.indexOf($$"$NTest|ARR|1$"))!!.parentOfType<ParadoxLocalisationCommandText>(withSelf = true)!!
        val cmdPlain = locFile.findElementAt(locFile.text.indexOf("GetName"))!!.parentOfType<ParadoxLocalisationCommandText>(withSelf = true)!!
        // 命令文本中非参数内的 `|` 会被拆分为命令参数分隔符，因此 `command_text` 本身不含 `|`
        val cmdSplit = locFile.findElementAt(locFile.text.indexOf("define:NTest|SPLIT"))!!.parentOfType<ParadoxLocalisationCommandText>(withSelf = true)!!

        assertTrue(ParadoxEvaluationService.isEvaluableForDefineReference(defStr))
        assertTrue(ParadoxEvaluationService.isEvaluableForDefineReference(arrStr))
        assertFalse(ParadoxEvaluationService.isEvaluableForDefineReference(plainStr))
        assertFalse(ParadoxEvaluationService.isEvaluableForDefineReference(propKey))
        assertTrue(ParadoxEvaluationService.isEvaluableForDefineReference(cmdDef))
        assertFalse(ParadoxEvaluationService.isEvaluableForDefineReference(cmdPlain))
        assertFalse(ParadoxEvaluationService.isEvaluableForDefineReference(cmdSplit))

        assertFalse(ParadoxEvaluationService.isEvaluableForArrayDefineReference(defStr))
        assertTrue(ParadoxEvaluationService.isEvaluableForArrayDefineReference(arrStr))
        assertFalse(ParadoxEvaluationService.isEvaluableForArrayDefineReference(cmdDef))
        assertTrue(ParadoxEvaluationService.isEvaluableForArrayDefineReference(cmdArr))
    }
}
