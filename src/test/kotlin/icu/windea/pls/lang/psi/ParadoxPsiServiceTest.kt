package icu.windea.pls.lang.psi

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.commentText
import icu.windea.pls.core.psi.PsiService
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.localisation.psi.ParadoxLocalisationScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptElementFactory
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptInlineMathScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxPsiService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPsiServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region getOwnedComments

    @Test
    fun getOwnedComments_withComments() {
        // 所有附着注释均返回（顺序从前向后）
        myFixture.configureByText(
            "test.txt",
            """
            # first
            # second
            some_key = <caret>value
            """.trimIndent()
        )
        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        val r = ParadoxPsiService.getOwnedComments(property)
        assertEquals(2, r.size)
        assertEquals("first", r[0].commentText)
        assertEquals("second", r[1].commentText)
    }

    @Test
    fun getOwnedComments_withoutComments() {
        // 无附着注释
        myFixture.configureByText(
            "test.txt",
            """
            some_key = <caret>value
            """.trimIndent()
        )
        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        val r = ParadoxPsiService.getOwnedComments(property)
        assertEquals(0, r.size)
    }

    // endregion

    // region getLineCommentText

    @Test
    fun getLineCommentText_emptyList() {
        // 空列表 → null
        val r = ParadoxPsiService.getLineCommentText(emptyList())
        assertNull(r)
    }

    @Test
    fun getLineCommentText_singleComment() {
        // 单条注释
        myFixture.configureByText(
            "test.txt",
            """
            # <caret>hello world
            """.trimIndent()
        )
        val comment = myFixture.findElementAtCaret()?.parentOfType<PsiComment>(withSelf = true)!!
        val r = ParadoxPsiService.getLineCommentText(listOf(comment))
        assertEquals("hello world<br>", r)
    }

    @Test
    fun getLineCommentText_multipleComments() {
        // 多条注释用 <br> 分隔
        myFixture.configureByText(
            "test.txt",
            """
            # <caret>line 1
            # line 2
            """.trimIndent()
        )
        val comment = myFixture.findElementAtCaret()?.parentOfType<PsiComment>(withSelf = true)!!
        val comments = PsiService.findSiblingComments(comment)
        val r = ParadoxPsiService.getLineCommentText(comments)
        assertEquals("line 1<br> line 2<br>", r)
    }

    // endregion

    // region inlineScriptedVariable

    @Test
    fun inlineScriptedVariable_inScript() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            @foo = 42
            k = <caret>@foo
            """.trimIndent()
        ) as ParadoxScriptFile
        val declaration = file.findChildrenOfType<ParadoxScriptScriptedVariable>().first()
        val ref = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptScriptedVariableReference>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedVariable(ref, TextRange.create(0, ref.textLength), declaration, project)
        }
        assertEquals(
            """
            @foo = 42
            k = 42
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun inlineScriptedVariable_inScript_stripsLeadingAt() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            @foo = 42
            k = <caret>@foo
            """.trimIndent()
        ) as ParadoxScriptFile
        val declaration = file.findChildrenOfType<ParadoxScriptScriptedVariable>().first()
        val ref = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptScriptedVariableReference>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            // 传入不含前缀 `@` 的局部范围，模拟替换结果以 `@` 开头（`@42`）时剥离前导 `@`
            ParadoxPsiService.inlineScriptedVariable(ref, TextRange.create(1, ref.textLength), declaration, project)
        }
        assertEquals(
            """
            @foo = 42
            k = 42
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun inlineScriptedVariable_inInlineMath_keepsValue() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            @foo = 10
            k = @[ <caret>@foo + 1 ]
            """.trimIndent()
        ) as ParadoxScriptFile
        val declaration = file.findChildrenOfType<ParadoxScriptScriptedVariable>().first()
        val ref = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptInlineMathScriptedVariableReference>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedVariable(ref, TextRange.create(0, ref.textLength), declaration, project)
        }
        assertEquals(
            """
            @foo = 10
            k = @[ 10 + 1 ]
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun inlineScriptedVariable_inLocalisation_unquotes() {
        val scriptFile = ParadoxScriptElementFactory.createFileFromText(project, "@foo = \"hello\"")
        val declaration = scriptFile.findChildrenOfType<ParadoxScriptScriptedVariable>().first()
        val locFile = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             k: "hi ${'$'}<caret>@foo${'$'}!"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val ref = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationScriptedVariableReference>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedVariable(ref, TextRange.create(0, ref.textLength), declaration, project)
        }
        assertEquals(
            """
            l_english:
             k: "hi hello!"
            """.trimIndent(),
            locFile.text
        )
    }

    @Test
    fun inlineScriptedVariable_nonReference_noOp() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            @foo = 42
            k = <caret>val
            """.trimIndent()
        ) as ParadoxScriptFile
        val declaration = file.findChildrenOfType<ParadoxScriptScriptedVariable>().first()
        val value = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        val before = file.text
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedVariable(value, TextRange.create(0, value.textLength), declaration, project)
        }
        assertEquals(before, file.text)
    }

    @Test
    fun inlineScriptedVariable_declarationWithoutValue_noOp() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "@empty =")
        val declaration = declFile.findChildrenOfType<ParadoxScriptScriptedVariable>().first()
        assertNull(declaration.scriptedVariableValue)
        val file = myFixture.configureByText("test.txt", "k = <caret>@empty") as ParadoxScriptFile
        val ref = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptScriptedVariableReference>(withSelf = true)!!
        val before = file.text
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedVariable(ref, TextRange.create(0, ref.textLength), declaration, project)
        }
        assertEquals(before, file.text)
    }

    // endregion

    // region inlineScriptedTrigger

    @Test
    fun inlineScriptedTrigger_yes_expandsAndRemovesOptimizeMemory() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(
            project,
            """
            my_trigger = {
                optimize_memory
                a = 1
                b = 2
            }
            """.trimIndent()
        )
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            trigger = {
                <caret>my_trigger = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertFalse(file.text.contains("my_trigger"))
        assertFalse(file.text.contains("optimize_memory"))
        assertTrue(file.text.contains("a = 1"))
        assertTrue(file.text.contains("b = 2"))
    }

    @Test
    fun inlineScriptedTrigger_no_singleLine_wrapsInNot() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "my_trigger = { a = 1 }")
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            trigger = {
                <caret>my_trigger = no
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertTrue(file.text.contains("NOT = { a = 1 }"))
        assertFalse(file.text.contains("my_trigger"))
    }

    @Test
    fun inlineScriptedTrigger_no_multiline_wrapsInNotAndRemovesOptimizeMemory() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(
            project,
            """
            my_trigger = {
                optimize_memory
                a = 1
                b = 2
            }
            """.trimIndent()
        )
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            trigger = {
                <caret>my_trigger = no
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertTrue(file.text.contains("NOT = {\n"))
        assertFalse(file.text.contains("optimize_memory"))
        assertTrue(file.text.contains("a = 1"))
        assertTrue(file.text.contains("b = 2"))
        assertFalse(file.text.contains("my_trigger"))
    }

    @Test
    fun inlineScriptedTrigger_withArgs_replacesParameters() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "my_trigger = { has_flag = ${'$'}FLAG${'$'} }")
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            trigger = {
                <caret>my_trigger = { FLAG = alpha }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertTrue(file.text.contains("has_flag = alpha"))
        assertFalse(file.text.contains("my_trigger"))
    }

    @Test
    fun inlineScriptedTrigger_edgeCases_noOp() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "my_trigger = { a = 1 }")
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val nonBlockDeclFile = ParadoxScriptElementFactory.createFileFromText(project, "my_trigger = yes")
        val nonBlockDeclaration = nonBlockDeclFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            trigger = {
                <caret>my_trigger = foo
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val before = file.text
        WriteCommandAction.runWriteCommandAction(project) {
            // 范围长度不匹配
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, 2), declaration, project)
            // 非属性键元素
            ParadoxPsiService.inlineScriptedTrigger(key.parent, TextRange.create(0, key.parent.textLength), declaration, project)
            // 声明非块
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, key.textLength), nonBlockDeclaration, project)
            // 调用值既非布尔也非块
            ParadoxPsiService.inlineScriptedTrigger(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertEquals(before, file.text)
    }

    // endregion

    // region inlineScriptedEffect

    @Test
    fun inlineScriptedEffect_yes_expandsAndRemovesOptimizeMemory() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(
            project,
            """
            my_effect = {
                optimize_memory
                x = 1
            }
            """.trimIndent()
        )
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            effect = {
                <caret>my_effect = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedEffect(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertFalse(file.text.contains("my_effect"))
        assertFalse(file.text.contains("optimize_memory"))
        assertTrue(file.text.contains("x = 1"))
    }

    @Test
    fun inlineScriptedEffect_no_deletesWholeProperty() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "my_effect = { x = 1 }")
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            effect = {
                keep = yes
                <caret>my_effect = no
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedEffect(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertTrue(file.text.contains("keep = yes"))
        assertFalse(file.text.contains("my_effect"))
        assertFalse(file.text.contains("x = 1"))
    }

    @Test
    fun inlineScriptedEffect_withArgs_replacesParameters() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "my_effect = { set_flag = ${'$'}FLAG${'$'} }")
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            effect = {
                <caret>my_effect = { FLAG = beta }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedEffect(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertTrue(file.text.contains("set_flag = beta"))
        assertFalse(file.text.contains("my_effect"))
    }

    @Test
    fun inlineScriptedEffect_emptyBlock_deletesCall() {
        val declFile = ParadoxScriptElementFactory.createFileFromText(project, "my_effect = { }")
        val declaration = declFile.findChildrenOfType<ParadoxScriptProperty>().first()
        val file = myFixture.configureByText(
            "test.txt",
            """
            effect = {
                <caret>my_effect = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineScriptedEffect(key, TextRange.create(0, key.textLength), declaration, project)
        }
        assertFalse(file.text.contains("my_effect"))
    }

    // endregion

    // region inlineInlineScript

    @Test
    fun inlineInlineScript_stringUsage_expandsFile() {
        val declaration = ParadoxScriptElementFactory.createFileFromText(project, "a = 1\nb = 2")
        val file = myFixture.configureByText(
            "test.txt",
            """
            root = {
                inline_script = <caret>"foo/bar"
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val value = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineInlineScript(value, TextRange.create(0, value.textLength), declaration, project)
        }
        assertFalse(file.text.contains("inline_script"))
        assertTrue(file.text.contains("a = 1"))
        assertTrue(file.text.contains("b = 2"))
    }

    @Test
    fun inlineInlineScript_blockUsageWithArgs_replacesParameters() {
        val declaration = ParadoxScriptElementFactory.createFileFromText(project, "key = ${'$'}VAL${'$'}")
        val file = myFixture.configureByText(
            "test.txt",
            """
            root = {
                inline_script = {
                    script = <caret>"foo/bar"
                    VAL = 123
                }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val value = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineInlineScript(value, TextRange.create(0, value.textLength), declaration, project)
        }
        assertFalse(file.text.contains("inline_script"))
        assertFalse(file.text.contains("script ="))
        assertTrue(file.text.contains("key = 123"))
    }

    @Test
    fun inlineInlineScript_emptyDeclaration_deletesUsage() {
        val declaration = ParadoxScriptElementFactory.createFileFromText(project, "   ")
        val file = myFixture.configureByText(
            "test.txt",
            """
            root = {
                inline_script = <caret>"foo/empty"
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val value = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineInlineScript(value, TextRange.create(0, value.textLength), declaration, project)
        }
        assertFalse(file.text.contains("inline_script"))
    }

    @Test
    fun inlineInlineScript_blankAfterArgReplacement_deletesUsage() {
        val declaration = ParadoxScriptElementFactory.createFileFromText(project, $$"$BODY$")
        val file = myFixture.configureByText(
            "test.txt",
            """
            root = {
                inline_script = {
                    script = <caret>"foo/blank"
                    BODY = "   "
                }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val value = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineInlineScript(value, TextRange.create(0, value.textLength), declaration, project)
        }
        assertFalse(file.text.contains("inline_script"))
    }

    @Test
    fun inlineInlineScript_nonUsage_noOp() {
        val declaration = ParadoxScriptElementFactory.createFileFromText(project, "a = 1")
        val file = myFixture.configureByText(
            "test.txt",
            """
            root = {
                other = <caret>"foo/bar"
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val value = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        val before = file.text
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineInlineScript(value, TextRange.create(0, value.textLength), declaration, project)
        }
        assertEquals(before, file.text)
    }

    // endregion

    // region inlineLocalisation

    @Test
    fun inlineLocalisation_replacesParameterWithUnquotedText() {
        val declFile = myFixture.configureByText(
            "decl_l_english.yml",
            """
            l_english:
             greeting: "world"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val declaration = declFile.findChildrenOfType<ParadoxLocalisationProperty>().first()
        val file = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             msg: "hello <caret>${'$'}greeting${'$'}!"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val parameter = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationParameter>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineLocalisation(parameter, TextRange.create(0, parameter.textLength), declaration, project)
        }
        assertEquals(
            """
            l_english:
             msg: "hello world!"
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun inlineLocalisation_emptyDeclarationValue_deletesParameter() {
        val declFile = myFixture.configureByText(
            "decl_l_english.yml",
            """
            l_english:
             empty: ""
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val declaration = declFile.findChildrenOfType<ParadoxLocalisationProperty>().first()
        val file = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             msg: "a<caret>${'$'}empty${'$'}b"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val parameter = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationParameter>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineLocalisation(parameter, TextRange.create(0, parameter.textLength), declaration, project)
        }
        assertEquals(
            """
            l_english:
             msg: "ab"
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun inlineLocalisation_nonParameter_noOp() {
        val declFile = myFixture.configureByText(
            "decl_l_english.yml",
            """
            l_english:
             greeting: "world"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val declaration = declFile.findChildrenOfType<ParadoxLocalisationProperty>().first()
        val file = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             <caret>msg: "hello"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val before = file.text
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.inlineLocalisation(property, TextRange.create(0, property.textLength), declaration, project)
        }
        assertEquals(before, file.text)
    }

    // endregion

    // region introduceLocalScriptedVariable

    @Test
    fun introduceLocalScriptedVariable_beforeTopLevelDefinitionWithComments() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            # doc comment
            <caret>def_a = { k = 1 }
            """.trimIndent()
        ) as ParadoxScriptFile
        val definition = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        lateinit var created: ParadoxScriptScriptedVariable
        WriteCommandAction.runWriteCommandAction(project) {
            created = ParadoxPsiService.introduceLocalScriptedVariable("v", "10", definition, project)
        }
        assertEquals("v", created.name)
        assertEquals("10", created.value)
        assertTrue(file.text.startsWith("@v = 10\n"))
        assertTrue(file.text.contains("# doc comment\ndef_a = { k = 1 }"))
    }

    @Test
    fun introduceLocalScriptedVariable_afterPreviousDefinition() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            def_a = { k = 1 }
            # comment for b
            <caret>def_b = { k = 2 }
            """.trimIndent()
        ) as ParadoxScriptFile
        val definition = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.introduceLocalScriptedVariable("v", "20", definition, project)
        }
        assertEquals(
            """
            def_a = { k = 1 }
            @v = 20
            # comment for b
            def_b = { k = 2 }
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun introduceLocalScriptedVariable_inFileContainer_withAndWithoutExistingVariables() {
        val fileWithVar = myFixture.configureByText("with_var.txt", "@a = 1\nk = 2") as ParadoxScriptFile
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.introduceLocalScriptedVariable("b", "2", fileWithVar, project)
        }
        assertEquals("@a = 1\n@b = 2\nk = 2", fileWithVar.text)

        val fileWithoutVar = myFixture.configureByText("no_var.txt", "k = 2") as ParadoxScriptFile
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.introduceLocalScriptedVariable("b", "2", fileWithoutVar, project)
        }
        assertEquals("k = 2\n@b = 2", fileWithoutVar.text)
    }

    // endregion

    // region introduceGlobalScriptedVariable

    @Test
    fun introduceGlobalScriptedVariable_withExistingVariables_appendsAfterLast() {
        val file = myFixture.configureByText(
            "global.txt",
            """
            @a = 1
            @b = 2
            other = yes
            """.trimIndent()
        ) as ParadoxScriptFile
        lateinit var created: ParadoxScriptScriptedVariable
        WriteCommandAction.runWriteCommandAction(project) {
            created = ParadoxPsiService.introduceGlobalScriptedVariable("c", "3", file, project)
        }
        assertEquals("c", created.name)
        assertEquals("3", created.value)
        assertEquals(
            """
            @a = 1
            @b = 2
            @c = 3
            other = yes
            """.trimIndent(),
            file.text
        )
    }

    @Test
    fun introduceGlobalScriptedVariable_withoutExistingVariables_appendsToEnd() {
        val file = myFixture.configureByText("global.txt", "other = yes") as ParadoxScriptFile
        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.introduceGlobalScriptedVariable("c", "3", file, project)
        }
        assertEquals("other = yes\n@c = 3", file.text)
    }

    // endregion

    private inline fun <reified T : PsiElement> PsiElement.findChildrenOfType(): List<T> {
        return PsiTreeUtil.findChildrenOfType(this, T::class.java).toList()
    }
}
