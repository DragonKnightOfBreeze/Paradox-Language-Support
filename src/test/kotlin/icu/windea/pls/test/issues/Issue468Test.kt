package icu.windea.pls.test.issues

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.script.complexExpression.IncorrectValueFieldExpressionInspection
import icu.windea.pls.lang.inspections.script.expression.UnresolvedExpressionInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#468](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/468) 的回归测试。
 *
 * 位于 `should_be_involved` 内的地理区域迭代器（如 `any_state_in_owens_valley`）被误报为未解析数据源：`Cannot resolve data source 'any_state_in_owens_valley' (expect matching: <script_value>, <static_value>)`。
 *
 * 原因：
 * - 模板别名（如 `alias[trigger:any_state_in_<geographic_region_short_key>]`）仅通过子名表达式进行匹配，不存在所属规则。模板匹配重构后，`ParadoxScriptExpressionMatchers.Core.ForTemplate` 要求非空规则，导致这类别名无法匹配，并由通用 `value_field` 兜底分支误报 `IncorrectValueFieldExpressionInspection`。
 *
 * 解决方案：
 * - 当 `config` 缺失时，`ForTemplate`、`ForTags` 与 `ForNameFormat` 改为通过 `CwtValueConfig.mock(configGroup, configExpression.expressionString)` 构造模拟规则，而非直接返回 `NotMatch`。
 * - 从规则解析模板的逻辑统一收口至 `CwtTemplateExpression.resolveFromConfig`，由 `ParadoxMatchResultFactory.forTemplate` 与 `ParadoxTemplateExpressionResolver` 共用。
 *
 * @see icu.windea.pls.lang.inspections.script.complexExpression.IncorrectValueFieldExpressionInspection
 * @see icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatcher.match
 * @see icu.windea.pls.config.config.CwtValueConfig.mock
 * @see icu.windea.pls.config.configExpression.CwtTemplateExpression.resolveFromConfig
 * @see icu.windea.pls.lang.match.util.ParadoxMatchResultFactory.forTemplate
 * @see icu.windea.pls.lang.manipulation.ParadoxConfigExpansionService.expandAndMatchAlias
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue468Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/468")
        initConfigGroups(project, ParadoxGameType.Vic3)
        myFixture.enableInspections(
            UnresolvedExpressionInspection::class.java,
            IncorrectValueFieldExpressionInspection::class.java,
        )
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testInspection_GeographicRegionIteratorInShouldBeInvolved() {
        markFileInfo(ParadoxGameType.Vic3, "common/geographic_regions/test.txt")
        myFixture.configureByFile("issues/468/common/geographic_regions/test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/journal_entries/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            test_journal_entry = {
                should_be_involved = {
                    any_state_in_owens_valley = {
                        OR = {
                            owner = ROOT
                            owner = {
                                is_subject_of = ROOT
                            }
                        }
                    }
                }
            }
            """.trimIndent()
        )

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
