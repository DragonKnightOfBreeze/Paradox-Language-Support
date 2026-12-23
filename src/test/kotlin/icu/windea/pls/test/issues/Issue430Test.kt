package icu.windea.pls.test.issues

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.completion.CompletionType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.manipulation.CwtConfigInlineService
import icu.windea.pls.config.util.CwtConfigManager
import icu.windea.pls.lang.inspections.script.complexExpression.IncorrectValueFieldExpressionInspection
import icu.windea.pls.lang.inspections.script.expression.UnresolvedExpressionInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.expectScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#430](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/430) 的回归测试。
 *
 * 地理区域短键（如 `greek_heartlands`）及其 `any_*_in_<geographic_region>` 迭代器失效：短键无法解析，迭代器既无法识别也无法补全。
 *
 * 原因：
 * - 在 `incomplete` 模式下解析 `ParadoxTemplateExpression` 时，一旦匹配到的引用片段文本为空（定义名尚未输入）便直接中止解析，但该模式下空片段不应中止。
 * - 收集补全适用规则时未先内联父规则即读取子规则，导致缺失内联子规则。
 * - 模板表达式的代码补全此前仅覆盖引用片段（如定义引用），未覆盖常量片段，需要完善 `incomplete` 模式下的匹配与解析逻辑。
 * - 模板匹配重构后，`ParadoxScriptExpressionMatchers.Core.ForTemplate` 要求传入非空规则以解析模板字符串，而展开别名（如 `alias[trigger:any_state_in_<geographic_region_short_key>]`）在匹配时仅暴露子名表达式（`config` 为 `null`），导致此类模板别名无法匹配，通用 `value_field` 兜底分支误报 `IncorrectValueFieldExpressionInspection`。现已让 `ForTemplate`、`ForTags` 与 `ForNameFormat` 在缺少所属规则时回退至基于数据表达式构造的模拟规则。
 *
 * @see icu.windea.pls.lang.inspections.script.expression.UnresolvedExpressionInspection
 * @see icu.windea.pls.lang.inspections.script.complexExpression.IncorrectValueFieldExpressionInspection
 * @see icu.windea.pls.lang.resolve.complexExpression.ParadoxTemplateExpression
 * @see icu.windea.pls.config.match.CwtTemplateMatchService.match
 * @see icu.windea.pls.lang.match.ParadoxTemplateMatchService.matches
 * @see icu.windea.pls.lang.codeInsight.completion.ParadoxCompletionManager
 * @see icu.windea.pls.config.manipulation.CwtConfigInlineService.inlineForConfig
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue430Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/430")
        initConfigGroups(project, ParadoxGameType.Vic3)
        myFixture.enableInspections(
            UnresolvedExpressionInspection::class.java,
            IncorrectValueFieldExpressionInspection::class.java,
        )
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region basic cases

    @Test
    fun testInspection_GeographicRegionShortKeyAndIterator() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByFile("issues/430/common/journal_entries/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_GeographicRegionIteratorForState() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_state_in_greek_heartlands = {
                        NOT = { owner = root }
                    }
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testCompletion_GeographicRegionIteratorForState() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_state_in_<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings!!, "greek_heartlands", "anatolia")
    }

    @Test
    fun testCompletion_GeographicRegionIterator() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_country_in_<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings!!, "greek_heartlands", "anatolia")
    }

    @Test
    fun testInspection_GeographicRegionIteratorInShouldBeInvolved() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                should_be_involved = {
                    any_state_in_greek_heartlands = {
                        NOT = { owner = root }
                    }
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion

    // region extended cases

    @Test
    fun testConfig_AliasWithTemplateSubNameAndSingleAliasRight() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Vic3)
        val alias = configGroup.aliasGroups["trigger"]?.get("any_state_in_<geographic_region_short_key>")?.firstOrNull()
        expectScope {
            alias.expectNotNull()
            alias.subNameExpression.type.expectEquals(CwtDataTypes.Template)
            val inlined = CwtConfigInlineService.inlineAlias(alias.config, alias)
            inlined.expectNotNull()
            // 作为属性键的模板表达式应被正确保留（不应是 `alias[...]`）
            inlined.keyExpression.type.expectEquals(CwtDataTypes.Template)
            inlined.keyExpression.expressionString.expectEquals("any_state_in_<geographic_region_short_key>")
            // 单别名应被内联为对应的块规则
            inlined.valueExpression.type.expectEquals(CwtDataTypes.Block)
        }
    }

    @Test
    fun testConfig_AliasTemplateShouldOutrankGenericDefinitionAlias() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Vic3)
        val genericAlias = configGroup.aliasGroups["trigger"]?.get("<script_value>")?.firstOrNull()
        val specificAlias = configGroup.aliasGroups["trigger"]?.get("any_state_in_<geographic_region_short_key>")?.firstOrNull()
        expectScope {
            genericAlias.expectNotNull()
            specificAlias.expectNotNull()
            val genericConfig = CwtConfigInlineService.inlineAlias(genericAlias.config, genericAlias)
            val specificConfig = CwtConfigInlineService.inlineAlias(specificAlias.config, specificAlias)
            genericConfig.expectNotNull()
            specificConfig.expectNotNull()
            // 模板表达式（作为属性键）比纯粹的定义引用更精确，应当被优先选择
            val selected = CwtConfigManager.selectSinglePrioritizedConfig(listOf(genericConfig, specificConfig))
            selected.expectNotNull()
            selected.keyExpression.type.expectEquals(CwtDataTypes.Template)
            selected.keyExpression.expressionString.expectEquals("any_state_in_<geographic_region_short_key>")
        }
    }

    @Test
    fun testConfig_ForShortKey() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Vic3)
        val typeName = "geographic_region_short_key"
        val typeConfig = configGroup.types[typeName]
        expectScope {
            typeConfig.expectNotNull()
            typeConfig.skipRootKey.expectEquals(listOf(listOf("any")))
            typeConfig.nameField.expectEquals("-")
        }
        val declarationConfig = configGroup.declarations[typeName]
        expectScope {
            declarationConfig.expectNotNull() // should be explicitly declared
            declarationConfig.config.value.expectEquals("scalar") // should be `scalar` (not `<geographic_region_short_key>`)
        }
    }

    @Test
    fun testInspection_ForShortKey() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            geographic_region_city_serenity = {
                short_key = "city_serenity"
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting() // should be no problems since `geographic_region_short_key = scalar` is explicitly added
    }

    @Test
    fun testCompletion_ForTemplateEmpty() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test_extended.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    <caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings!!, "any_country_in_")
    }

    @Test
    fun testCompletion_ForTemplateWithPrefix() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test_extended.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings!!, "any_country_in_")
    }

    @Test
    fun testCompletion_ForTemplateWithLongerPrefix() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test_extended.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_country_in<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        // NOTE 该输入只有唯一一个候选项（`any_country_in_`），若不禁用自动补全，
        //  `myFixture.complete` 会直接插入候选项并修改 PSI，导致意外报错：PSI and index do not match.
        //  参见 `Issue374Test.testCompletion_DynamicValue`。
        val settings = CodeInsightSettings.getInstance()
        val autoComplete = settings.AUTOCOMPLETE_ON_CODE_COMPLETION
        settings.AUTOCOMPLETE_ON_CODE_COMPLETION = false
        try {
            myFixture.complete(CompletionType.BASIC)
            assertContainsElements(myFixture.lookupElementStrings!!, "any_country_in_")
        } finally {
            settings.AUTOCOMPLETE_ON_CODE_COMPLETION = autoComplete
        }
    }

    @Test
    fun testCompletion_ForReferenceSnippetEmpty() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test_extended.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_country_in_<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val lookupElementStrings = myFixture.lookupElementStrings!!
        assertSize(3, lookupElementStrings)
        assertContainsElements(lookupElementStrings, "city_silence", "city_silent", "city_serenity")
    }

    @Test
    fun testCompletion_ForReferenceSnippetWithPrefix() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test_extended.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_country_in_city_<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val lookupElementStrings = myFixture.lookupElementStrings!!
        assertSize(3, lookupElementStrings)
        assertContainsElements(lookupElementStrings, "city_silence", "city_silent", "city_serenity")
    }

    @Test
    fun testCompletion_ForReferenceSnippetWithLongerPrefix() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/430/common/geographic_regions/test_extended.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                is_shown_when_inactive = {
                    any_country_in_city_si<caret> = {}
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val lookupElementStrings = myFixture.lookupElementStrings!!
        assertSize(2, lookupElementStrings)
        assertContainsElements(lookupElementStrings, "city_silence", "city_silent")
    }

    // endregion
}
