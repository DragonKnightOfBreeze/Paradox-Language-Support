package icu.windea.pls.lang.inspections.script.expression

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ep.ChronicleEpBundle
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import icu.windea.pls.test.dsl.expectScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see UnresolvedExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnresolvedExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris) // on demand
        myFixture.enableInspections(UnresolvedExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun configureLocalisationFile() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_test_locs.yml")
        myFixture.configureByFile("features/inspections/localisation/00_test_locs.yml")
    }

    // region basic

    @Test
    fun smoke_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                index = 0
                tags = { start }
                message_part = { say = hello_world }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedTopPropertyKey_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `say` (expect matching: index, tags, message_part, include, notes)"
            """
            start_message = {
                ${error(m1)}say${errorEnd()} = hello
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedTopPropertyValue__failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `dynamic` (expect matching: int[0..inf])"
            """
            start_message = {
                index = ${error(m1)}dynamic${errorEnd()}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedLeafPropertyKey_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `send` (expect matching: hint, say)"
            """
            start_message = {
                index = 0
                tags = { start }
                message_part = { ${error(m1)}send${errorEnd()} = farewell }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedLeafPropertyValue_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `{...}` (expect matching: scalar)"
            """
            start_message = {
                index = 0
                tags = { start }
                message_part = { say = ${error(m1)}{}${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedLeafDirectValue_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `delay` (expect matching: hidden)"
            """
            start_message = {
                index = 0
                tags = { start }
                message_part = { ${error(m1)}delay${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // region parameterized

    @Test
    fun mismatchedParameterizedTopProperty_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `info_\$param\$` (expect matching: index, tags, message_part, include, notes)"
            """
            start_message = {
                ${error(m1)}info_$p${errorEnd()} = { say = hello_world }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun mismatchedParameterizedTopProperty_unresolvedLeafPropertyKey_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `info_\$param\$` (expect matching: index, tags, message_part, include, notes)"
            """
            start_message = {
                index = 0
                tags = { start }
                ${error(m1)}info_$p${errorEnd()} = { send = farewell }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun mismatchedParameterizedTopProperty_unresolvedLeafDirectValue_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `info_\$param\$` (expect matching: index, tags, message_part, include, notes)"
            """
            start_message = {
                index = 0
                tags = { start }
                ${error(m1)}info_$p${errorEnd()} = { delay }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedTopProperty_success() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                message_$p = { say = hello_world }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedTopProperty_unresolvedLeafPropertyKey_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `send` (expect matching: hint, say)"
            """
            start_message = {
                index = 0
                tags = { start }
                message_$p = { ${error(m1)}send${errorEnd()} = farewell }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedTopProperty_unresolvedLeafPropertyValue_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `{...}` (expect matching: scalar)"
            """
            start_message = {
                index = 0
                tags = { start }
                message_$p = { say = ${error(m1)}{}${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedTopProperty_unresolvedLeafDirectValue_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `delay` (expect matching: hidden)"
            """
            start_message = {
                index = 0
                tags = { start }
                message_$p = { ${error(m1)}delay${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedTopProperty_withInferredType_noEffect_success() {
        val p = "\$part$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                message_$p = { say = hello_world }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_success() {
        val p = "\$param$"

        // $param$ -> message_part (matched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                $p = { say = hello_world }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_unresolvedLeafPropertyKey_failed() {
        val p = "\$param$"

        // $param$ -> message_part (mismatched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `send` (expect matching: hint, say, note)"
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { ${error(m1)}send${errorEnd()} = farewell }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_unresolvedLeafPropertyValue_failed() {
        val p = "\$param$"

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `{...}` (expect matching: scalar)"
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { say = ${error(m1)}{}${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_lenientMatchedLeafDirectValue_success() {
        val p = "\$param$"

        // $param$ -> tags (matched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { delay }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_unresolvedLeafDirectValue_failed() {
        val p = "\$param$"

        // $param$ -> ? (mismatched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `{...}` (expect matching: hidden, value[message_tag])"
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { ${error(m1)}{}${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_withInferredType_mismatchedLeafPropertyKey_failed() {
        val p = "\$message_part$"

        // $param$ -> message_part (mismatched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `send` (expect matching: hint, say, note)"
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { ${error(m1)}send${errorEnd()} = farewell }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_withInferredType_exactMatchedLeafDirectValue_success() {
        val p = "\$message_part$"

        // $param$ -> message_part (matched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { hidden }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun fullParameterizedTopProperty_withInferredType_lenientMatchedLeafDirectValue_failed() {
        val p = "\$message_part$"

        // $param$ -> message_part (mismatched)
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve value expression `delay` (expect matching: hidden)"
            """
            start_message = {
                index = 0
                tags = { start }
                $p = { ${error(m1)}delay${errorEnd()} }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedScope_success() {
        val scopeParam = "\$SCOPE$"

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt") {
            """
            <caret>test_effect = {
                ${scopeParam} = {
                    pass = yes
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
        expectScope {
            val prop = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>().expectNotNull()
            val definitionInfo = prop.definitionInfo.expectNotNull()
            definitionInfo.type.expectEquals("scripted_effect")
        }
    }

    @Test
    fun parameterizedEffect_removeFlag_success() {
        val scopeTypeParam = "\$SCOPE_TYPE$"

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt") {
            """
            <caret>test_effect = {
                remove_${scopeTypeParam}_flag = flag_a
                remove_${scopeTypeParam}_flag = flag_b
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
        expectScope {
            val prop = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>().expectNotNull()
            val definitionInfo = prop.definitionInfo.expectNotNull()
            definitionInfo.type.expectEquals("scripted_effect")
        }
    }

    @Test
    fun parameterizedEffectAndScope_removeFlag_success() {
        val scopeParam = "\$SCOPE$"
        val scopeTypeParam = "\$SCOPE_TYPE$"

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt") {
            """
            <caret>test_effect = {
                ${scopeParam} = {
                    remove_${scopeTypeParam}_flag = flag_a
                    remove_${scopeTypeParam}_flag = flag_b
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
        expectScope {
            val prop = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>().expectNotNull()
            val definitionInfo = prop.definitionInfo.expectNotNull()
            definitionInfo.type.expectEquals("scripted_effect")
        }
    }

    // endregion

    // region blockMatch

    @Test
    fun blockMatch_empty_vs_empty_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_dimension = {
                set_empty = {}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun blockMatch_empty_vs_orEmpty_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_dimension = {
                set_or_empty = {}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun blockMatch_empty_vs_notEmpty_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_dimension = {
                set = {}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun blockMatch_lenient_vs_notEmpty_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_dimension = {
                set = { x = 1 }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun blockMatch_exact_vs_notEmpty_success() {
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_dimension = {
                set = { x = 1 y = 1 }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun blockMatch_conflicting_vs_notEmpty_ignored() {
        // checked by `ConflictingExpressionInspection`
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_dimension = {
                set = { x = 1 height = 1 }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun blockMatch_mismatched_vs_notEmpty_failed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/dimensions/test.txt")
        myFixture.configureByText("test.txt") {
            val m1 = "Cannot resolve key expression `z` (expect matching: x, y, width, height)"
            """
            test_dimension = {
                set = { ${error(m1)}z${errorEnd()} = 1 }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // region snippetMatch

    @Test
    fun snippetMatch_definitionSnippet_matched_success() {
        // 定义引用片段采用宽松策略，只要求至少一个模板参数（`test_a`）可以匹配
        markFileInfo(ParadoxGameType.Stellaris, "common/test_types/test.txt")
        myFixture.configureByText("test.txt") {
            """
            test_a = {}
            first_type = {
                snippet_def = test
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun snippetMatch_definitionSnippet_unmatched_failed() {
        // 不存在匹配的定义引用片段，按原有逻辑报告未解析的表达式
        markFileInfo(ParadoxGameType.Stellaris, "common/test_types/test.txt")
        myFixture.configureByText("test.txt") {
            val expected = $$"""<test_type>|$_a,b_$"""
            val m1 = "Cannot resolve value expression `unknown` (expect matching: $expected)"
            """
            first_type = {
                snippet_def = ${error(m1)}unknown${errorEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun snippetMatch_localisationSnippet_matched_success() {
        // 本地化引用片段采用宽松策略，只要求至少一个模板参数（`test_desc`）可以匹配
        configureLocalisationFile()
        markFileInfo(ParadoxGameType.Stellaris, "common/test_types/test.txt")
        myFixture.configureByText("test.txt") {
            """
            first_type = {
                snippet_loc = test
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun snippetMatch_localisationSnippet_unmatched_failed() {
        // 不存在匹配的本地化引用片段，按原有逻辑报告未解析的表达式
        configureLocalisationFile()
        markFileInfo(ParadoxGameType.Stellaris, "common/test_types/test.txt")
        myFixture.configureByText("test.txt") {
            val expected = $$"localisation|$_desc,$_effect"
            val m1 = "Cannot resolve value expression `unknown` (expect matching: $expected)"
            """
            first_type = {
                snippet_loc = ${error(m1)}unknown${errorEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion

    // region ignored

    @Test
    fun noSemantic_ignored() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", """
            hint = hello_world
        """.trimIndent())
        myFixture.checkHighlighting()
    }

    @Test
    fun outOfDefinitionDeclaration_ignored() {
        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt", """
            hint = hello_world
        """.trimIndent())
        myFixture.checkHighlighting()
    }

    @Test
    fun smoke_incorrectFileExtension_ignored() {
        markFileInfo(ParadoxGameType.Stellaris, "common/includes/include.gfx")
        myFixture.configureByText("include.gfx", "# nothing")

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                index = 0
                tags = { start }
                message_part = { say = hello_world }
                include = "common/includes/include.gfx"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun smoke_unresolvedPathReference_ignored() {
        markFileInfo(ParadoxGameType.Stellaris, "common/includes/include.txt")
        myFixture.configureByText("include.txt", "# nothing")

        markFileInfo(ParadoxGameType.Stellaris, "common/messages/test.txt")
        myFixture.configureByText("test.txt") {
            """
            start_message = {
                index = 0
                tags = { start }
                message_part = { say = hello_world }
                include = "common/includes/unresolved.txt"
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // region wrongBoolean

    @Test
    fun wrongBoolean_available() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_entities/test.txt")
        myFixture.configureByText("test.txt") {
            fun m(vararg params: Any) = ChronicleEpBundle.message("unresolvedExpression.wrongBoolean.desc.1", *params)
            """
            test = {
                status = yes
                status = no
                status = ${error(m("yes", "\"yes\""))}"yes"${errorEnd()}
                status = ${error(m("no", "\"no\""))}"no"${errorEnd()}
                status = ${error(m("yes", "\"True\""))}"True"${errorEnd()}
                status = ${error(m("no", "\"false\""))}"false"${errorEnd()}
                status = ${error(m("yes", "Yes"))}Yes${errorEnd()}
                status = ${error(m("no", "NO"))}NO${errorEnd()}
                status = ${error(m("yes", "TRUE"))}TRUE${errorEnd()}
                status = ${error(m("no", "False"))}False${errorEnd()}
                status = ${error(m("yes", "on"))}on${errorEnd()}
                status = ${error(m("no", "OFF"))}OFF${errorEnd()}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun wrongBoolean_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_entities/test.txt")
        myFixture.configureByText("test.txt") {
            fun m(text: String) = "Cannot resolve value expression `$text` (expect matching: bool)"
            """
            test = {
                status = ${error(m("\"<yes?>\""))}"<yes?>"${errorEnd()}
                status = ${error(m("\"<no...>\""))}"<no...>"${errorEnd()}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // region adrRegression

    @Test
    fun parameterValue_scriptSnippet_noFalsePositive_success() {
        // 对应 ADR `unresolved-expression-inspection-fix`：普通参数值整段为脚本片段时不应误报
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_callee.txt")
        myFixture.configureByText(
            "00_callee.txt",
            $$"""
            callee_effect = {
                if = {
                    limit = {
                        $PRE_LOOP_CONDITIONS$
                    }
                    $PRE_LOOP_EFFECTS$
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/01_caller.txt")
        myFixture.configureByText("01_caller.txt") {
            """
            caller_effect = {
                callee_effect = {
                    PRE_LOOP_CONDITIONS = "NOT = { always = yes }"
                    PRE_LOOP_EFFECTS = "clear_aura_clashing_flags = yes"
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun invertedSwitch_unresolvedKey_reportsOnKeyNotValue() {
        // 对应 ADR `unresolved-expression-inspection-fix`：`lenient = false, forExpression = true` 应将错误定位在未解析的键上
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_switch.txt")
        myFixture.configureByText("00_switch.txt") {
            val m1 = "Cannot resolve key expression `unknown_predefined_effect` (expect matching: alias_name[effect])"
            """
            test_switch_effect = {
                inverted_switch = {
                    trigger = is_storm_type
                    case_1 = {
                        ${error(m1)}unknown_predefined_effect${errorEnd()} = { TECH = tech_1 }
                    }
                }
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    // endregion

    // TODO 3.1.0+ [test] subtypesMismatchedDefinition

    // TODO 3.1.0+ [test] from ADR, #unresolved-expression-inspection-fix

    // TODO [test] more tests
}
