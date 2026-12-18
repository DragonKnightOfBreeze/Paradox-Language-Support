package icu.windea.pls.test.chronicle

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.inspections.script.common.DuplicateScriptedVariablesInspection
import icu.windea.pls.lang.references.ParadoxScriptedVariablePsiReference
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.ExpectDsl
import icu.windea.pls.test.dsl.HighlightingDsl
import icu.windea.pls.test.dsl.configureByText
import icu.windea.pls.test.dsl.expectScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 用作展示的平台测试。使用 DSL 风格。
 *
 * @see ChronicleTestScope
 * @see ExpectDsl
 * @see HighlightingDsl
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ChronicleHelloWorldDslTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("chronicle")
        markConfigDirectory("chronicle/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun the_waker_test() {
        markFileInfo(ParadoxGameType.Stellaris, "common/tests/greetings/00_greetings.txt")
        myFixture.configureByText("00_greetings.txt") {
            """
            the_waker = {
                <caret>on_written = {
                    do = seeking_and_explonating
                }
            }
            """.trimIndent()
        }

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>().expectNotNull()
            property.name.expectEquals("on_written")
        }
    }

    @Test
    fun the_waked_test() {
        // `<caret>` should be after `@`
        markFileInfo(ParadoxGameType.Stellaris, "common/tests/greetings/01_greetings.txt")
        myFixture.configureByText("01_greetings.txt") {
            """
            @answer = 42
            @answer = NaN
            @expected_answer = "greetings"
            the_waked = {
                on_waked = {
                    do = answer
                    value = @<caret>answer
                }
            }
            """.trimIndent()
        }

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            val reference = myFixture.findReferenceAtCaret().expectIs<ParadoxScriptedVariablePsiReference>()
            reference.resolve()?.value.expectEquals("NaN")
        }
    }

    @Test
    fun the_waked_completion_test() {
        // `<caret>` should be after `@`
        markFileInfo(ParadoxGameType.Stellaris, "common/tests/greetings/01_greetings.txt")
        myFixture.configureByText("01_greetings.txt") {
            """
            @answer = 42
            @answer = NaN
            @expected_answer = "greetings"
            the_waked = {
                on_waked = {
                    do = answer
                    value = @<caret>
                }
            }
            """.trimIndent()
        }

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        expectScope {
            myFixture.complete(CompletionType.BASIC)
            val lookupElementStrings = myFixture.lookupElementStrings!!
            lookupElementStrings.expectUnorderedEquals("answer", "expected_answer")
        }
    }

    @Test
    fun the_waked_highlighting_test() {
        myFixture.enableInspections(DuplicateScriptedVariablesInspection::class.java)

        // tag markers should be surrounding `@v`, rather than `@v = v`
        markFileInfo(ParadoxGameType.Stellaris, "common/tests/greetings")
        myFixture.configureByText("01_greetings.txt") {
            val m = ChronicleInspectionBundle.message("script.duplicateScriptedVariables.desc", "answer")
            """
            ${warning(m)}@answer${warningEnd()} = 42
            ${warning(m)}@answer${warningEnd()} = NaN
            @expected_answer = "greetings"
            the_waked = {
                on_waked = {
                    do = answer
                    value = @answer
                }
            }
            """.trimIndent()
        }

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
