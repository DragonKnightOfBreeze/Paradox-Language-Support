package icu.windea.pls.lang.codeInsight.completion

import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionContributorEP
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.template.ExpressionContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.extensions.DefaultPluginDescriptor
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.TextRange
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ProcessingContext
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.core.codeInsight.completion.GlobalCompletionContext
import icu.windea.pls.cwt.CwtLanguage
import icu.windea.pls.cwt.psi.CwtPropertyKey
import icu.windea.pls.lang.codeInsight.completion.cwt.CwtCompletionContributor
import icu.windea.pls.lang.codeInsight.completion.cwt.CwtCompletionProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * CWT Schema 与模板补全测试。
 *
 * @see CwtCompletionContributor
 * @see CwtCompletionProvider
 * @see CwtCompletionManager
 * @see CwtCompletionFactory
 * @see CwtCompletionTemplateExpression
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtCompletionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/completion")
        markConfigDirectory("features/completion/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun dummyExpressionContext(editor: Editor? = null): ExpressionContext {
        return Proxy.newProxyInstance(
            ExpressionContext::class.java.classLoader,
            arrayOf(ExpressionContext::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getProject" -> project
                "getEditor" -> editor
                "getStartOffset" -> 0
                "getTemplateStartOffset" -> 0
                "getTemplateEndOffset" -> 0
                else -> null
            }
        } as ExpressionContext
    }

    // region Schema Keys, Values & Insert Handlers

    @Test
    fun topLevelSchemaKeys_completesContainersAndTemplates() {
        myFixture.configureByText("sample.cwt", "<caret>")

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(
            strings,
            "types",
            "enums",
            "links",
            "rows",
            "modifiers",
            "single_alias[\$single_alias$]",
            "alias_name[\$alias_name\$:\$alias_sub_name$]",
        )
    }

    @Test
    fun nestedTypeSchema_completesKeysEnumValuesBoolAndInsertsBraces() {
        myFixture.configureByText(
            "sample.cwt",
            """
            types = {
                type[my_type] = {
                    <caret>
                }
            }
            """.trimIndent(),
        )

        myFixture.complete(CompletionType.BASIC)
        val typeKeys = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(typeKeys, "path", "path_extension", "path_strict", "severity", "skip_root_key", "localisation")

        // Enum value completion (`severity`)
        myFixture.configureByText(
            "sample_enum.cwt",
            """
            types = {
                type[my_type] = {
                    severity = <caret>
                }
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        assertSameElements(myFixture.lookupElementStrings.orEmpty(), "error", "warning", "info", "hint")

        // Bool value completion (`path_strict`)
        myFixture.configureByText(
            "sample_bool.cwt",
            """
            types = {
                type[my_type] = {
                    path_strict = <caret>
                }
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        assertSameElements(myFixture.lookupElementStrings.orEmpty(), "yes", "no")

        // InsertHandler for block key (`skip_root_key` -> `skip_root_key = { <caret> }`)
        myFixture.configureByText(
            "sample_insert.cwt",
            """
            types = {
                type[my_type] = {
                    skip_root_<caret>
                }
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult(
            """
            types = {
                type[my_type] = {
                    skip_root_key = { <caret> }
                }
            }
            """.trimIndent(),
        )
    }

    // endregion

    // region Schema Options & Declaration Fallback

    @Test
    fun schemaOptions_completesOptionKeysFlagsAndCardinality() {
        // Option keys on `type[...]`
        myFixture.configureByText(
            "opt_type.cwt",
            """
            types = {
                ## <caret>
                type[my_type] = {
                    path = "common/my"
                }
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "push_scope", "replace_scopes", "type_key_filter")

        // Option flags on `localisation` rule
        myFixture.configureByText(
            "opt_loc.cwt",
            """
            types = {
                type[my_type] = {
                    localisation = {
                        ## <caret>
                        name = "$"
                    }
                }
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        assertSameElements(myFixture.lookupElementStrings.orEmpty(), "required", "optional", "primary")

        // Declaration fallback option keys & cardinality value completion
        myFixture.configureByText(
            "opt_decl.cwt",
            """
            my_declaration = {
                ## <caret>
                prop = scalar
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "cardinality", "push_scope", "replace_scopes", "predicate")

        myFixture.configureByText(
            "opt_card.cwt",
            """
            my_declaration = {
                ## cardinality = <caret>
                prop = scalar
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        // NOTE 3.1.1 已在生产环境验证去除 `CwtCompletionFactory.LOOKUP_ELEMENT_CARDINALITY` 上的 `.withCompletionId()` 后补全正常生效（此前失效系 `wrapForConfig` 与 `computeElement` 双重去重所致）。
        assertSameElements(myFixture.lookupElementStrings.orEmpty(), "0..1", "1..1", "0..inf", "1..inf")
    }

    @Test
    fun plainFallback_completesKeywordsForUnquotedValuesAndSkipsQuoted() {
        myFixture.configureByText(
            "plain.cwt",
            """
            custom_decl = {
                plain_key = <caret>
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected yes in $strings", "yes" in strings)
        assertTrue("Expected no in $strings", "no" in strings)
        assertTrue("Expected block folder {...}", myFixture.lookupElements.orEmpty().any { it.lookupString == "" })

        // Quoted value should not trigger fallback keyword completion
        myFixture.configureByText(
            "plain_quoted.cwt",
            """
            custom_decl = {
                plain_key = "<caret>"
            }
            """.trimIndent(),
        )
        myFixture.complete(CompletionType.BASIC)
        val quotedElements = myFixture.lookupElements.orEmpty()
        assertFalse("yes should not appear inside quotes", quotedElements.any { it.lookupString == "yes" })
    }

    // endregion

    // region Template Expression Resolution & Lookup

    @Test
    fun templateExpression_resolve_distinguishesEnumParameterAndNonTemplate() {
        val file = myFixture.configureByText("tpl_resolve.cwt", "types = { <caret>type[x] = {} }")
        val element = file.findElementAt(myFixture.caretOffset)!!.parent as CwtPropertyKey
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Core)
        val globalContext = GlobalCompletionContext.create(
            element,
            captureCompletionParameters(),
            ProcessingContext(),
        )
        val context = CwtCompletionContext(
            globalContext = globalContext,
            keyword = "",
            configGroup = configGroup,
            schema = configGroup.schemas.firstOrNull(),
        )

        val range = TextRange.from(0, 14)
        val enumExpr = CwtCompletionTemplateExpression.resolve(context, range, "\$enum:severity\$")
        assertTrue(enumExpr is CwtCompletionTemplateExpression.Enum)
        assertEquals("severity", (enumExpr as CwtCompletionTemplateExpression.Enum).name)
        assertEquals("\$enum:severity\$", enumExpr.calculateResult(null)?.toString())

        val paramExpr = CwtCompletionTemplateExpression.resolve(context, range, "\$type\$")
        assertTrue(paramExpr is CwtCompletionTemplateExpression.Parameter)
        assertEquals("type", (paramExpr as CwtCompletionTemplateExpression.Parameter).name)

        assertNull(CwtCompletionTemplateExpression.resolve(context, range, "plain_text"))
    }

    @Test
    fun templateExpression_calculateLookupItems_completesEnumAndConfigGroupParameters() {
        val file = myFixture.configureByText(
            "tpl_items.cwt",
            """
            types = {
                type[test_item] = {
                    <caret>subtype[x] = {}
                }
            }
            """.trimIndent(),
        )
        val element = file.findElementAt(myFixture.caretOffset)!!.parent as CwtPropertyKey
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val globalContext = GlobalCompletionContext.create(
            element,
            captureCompletionParameters(),
            ProcessingContext(),
        )
        val context = CwtCompletionContext(
            globalContext = globalContext,
            keyword = "",
            configGroup = configGroup,
            schema = configGroup.schemas.firstOrNull(),
        )
        val exprCtx = dummyExpressionContext()

        val enumExpr = CwtCompletionTemplateExpression.resolve(context, TextRange.EMPTY_RANGE, "\$enum:link_type\$")!!
        val enumItems = enumExpr.calculateLookupItems(exprCtx)!!.map { it.lookupString }
        assertSameElements(enumItems, "scope", "value", "both")

        val typeExpr = CwtCompletionTemplateExpression.resolve(context, TextRange.EMPTY_RANGE, "\$type\$")!!
        val typeItems = typeExpr.calculateLookupItems(exprCtx)!!.map { it.lookupString }
        assertTrue("Expected test_item in $typeItems", "test_item" in typeItems)

        val subtypeExpr = CwtCompletionTemplateExpression.resolve(context, TextRange.EMPTY_RANGE, "\$subtype\$")!!
        val subtypeItems = subtypeExpr.calculateLookupItems(exprCtx)!!.map { it.lookupString }
        assertTrue("Expected special subtype in $subtypeItems", "special" in subtypeItems)
    }

    private fun captureCompletionParameters(): CompletionParameters {
        capturedCompletionParameters = null
        val disposable = Disposer.newDisposable(testRootDisposable, "captureCompletionParameters")
        val ep = CompletionContributorEP(
            CwtLanguage.id,
            CapturingCompletionContributor::class.java.name,
            DefaultPluginDescriptor("cwt-completion-test"),
        )
        CompletionContributor.EP.point.registerExtension(ep, disposable)
        try {
            myFixture.complete(CompletionType.BASIC)
        } finally {
            Disposer.dispose(disposable)
        }
        return capturedCompletionParameters!!
    }

    class CapturingCompletionContributor : CompletionContributor() {
        override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
            capturedCompletionParameters = parameters
        }
    }

    companion object {
        private var capturedCompletionParameters: CompletionParameters? = null
    }

    // endregion
}
