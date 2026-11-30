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
 * See: [#468](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/468)
 *
 * A geographic region iterator such as `any_state_in_owens_valley` inside `should_be_involved`
 * was reported as an unresolved data source:
 * `Cannot resolve data source 'any_state_in_owens_valley' (expect matching: <script_value>, <static_value>)`.
 *
 * Cause:
 * - Template aliases (e.g., `alias[trigger:any_state_in_<geographic_region_short_key>]`) are matched
 *   from their sub-name expression only, where no owning config is available. After the template
 *   matching refactor, `ParadoxScriptExpressionMatchers.Core.ForTemplate` required a non-null config,
 *   so these aliases never matched and the generic `value_field` fallback produced a false-positive
 *   `IncorrectValueFieldExpressionInspection` error.
 *
 * Solution:
 * - `ForTemplate`, `ForTags`, and `ForNameFormat` now build a mock config with
 *   `CwtValueConfig.mock(configGroup, configExpression.expressionString)` when `config` is absent,
 *   instead of returning `NotMatch` directly.
 * - Template resolution from a config is centralized in `CwtTemplateExpression.resolveFromConfig`,
 *   which `ParadoxMatchResultFactory.forTemplate` and `ParadoxTemplateExpressionResolver` share.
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
