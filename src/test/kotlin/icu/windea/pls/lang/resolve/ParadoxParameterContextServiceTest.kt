package icu.windea.pls.lang.resolve

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.tupleOf
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxParameterContextService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxParameterContextServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Resolve Arguments & Replace Text

    @Test
    fun resolveArguments_collectsValidParameterNamesAndSkipsInvalid() {
        val file = myFixture.configureByText(
            "args.txt",
            """
            call = {
                VALID_ARG = 10
                "BAD PARAM" = 20
                BAD-ARG = 30
                ok_arg = "hello"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val block = file.block!!.propertyList[0].block!!
        val args = ParadoxParameterContextService.resolveArguments(block)
        assertEquals(listOf(tupleOf("VALID_ARG", "10"), tupleOf("ok_arg", "\"hello\"")), args)
    }

    @Test
    fun replaceTextWithArgs_directModeUnquotesAndSubstitutes() {
        val file = myFixture.configureByText(
            "direct.txt",
            "k = { a = ${'$'}P1${'$'} b = \"${'$'}P2${'$'}\" }",
        ) as ParadoxScriptFile
        val result = ParadoxParameterContextService.replaceTextWithArgs(
            file.block!!.propertyList[0],
            listOf(tupleOf("P1", "\"alpha\""), tupleOf("P2", "\"beta\"")),
            direct = true,
        )
        assertEquals("k = { a = alpha b = \"beta\" }", result)
    }

    @Test
    fun replaceTextWithArgs_psiModeEvaluatesConditionalBlocksAndNegations() {
        val file = myFixture.configureByText(
            "psi_replace.txt",
            """
            body = {
                val = ${'$'}X${'$'}
                [[SHOW]
                    shown = yes
                ]
                [[!HIDE]
                    kept_on_no = yes
                ]
                [[DROP]
                    dropped = yes
                ]
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val body = file.block!!.propertyList[0]
        val args = listOf(
            tupleOf("X", "42"),
            tupleOf("SHOW", "yes"),
            tupleOf("HIDE", "no"),
            tupleOf("DROP", "no"),
        )
        val result = WriteCommandAction.runWriteCommandAction(project, ThrowableComputable {
            ParadoxParameterContextService.replaceTextWithArgs(body, args, direct = false)
        })
        assertTrue(result.contains("val = 42"))
        assertTrue(result.contains("shown = yes"))
        assertTrue(result.contains("kept_on_no = yes"))
        assertFalse(result.contains("dropped = yes"))
    }

    // endregion
}
