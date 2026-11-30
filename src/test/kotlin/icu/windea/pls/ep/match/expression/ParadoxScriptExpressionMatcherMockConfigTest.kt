package icu.windea.pls.ep.match.expression

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.lang.match.ParadoxExpressionMatchContext
import icu.windea.pls.lang.match.ParadoxMatchResult
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.expressions.ParadoxExpression
import icu.windea.pls.script.ParadoxScriptFileType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 覆盖规则展开等未传入所属规则的场景（`config == null`）下的模拟规则兜底逻辑。
 *
 * @see ParadoxScriptExpressionMatcher.match
 * @see ParadoxCoreScriptExpressionMatcher.ForTemplate
 * @see ParadoxCoreScriptExpressionMatcher.ForTags
 * @see ParadoxCoreScriptExpressionMatcher.ForNameFormat
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptExpressionMatcherMockConfigTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/468")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.configureByText(ParadoxScriptFileType, "test = {}")
        myFixture.file.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/test.txt")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun match(
        matcher: ParadoxScriptExpressionMatcher,
        text: String,
        configExpressionText: String,
    ): ParadoxMatchResult {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val configExpression = CwtDataExpression.resolve(configExpressionText, CwtDataExpressionRole.Key)
        val context = ParadoxExpressionMatchContext(
            myFixture.file,
            ParadoxExpression.resolve(text, true),
            configGroup,
        )
        return matcher.match(context, configExpression, null)!!
    }

    @Test
    fun testForTemplate_WithoutConfig_usesMockConfig() {
        val result = match(
            ParadoxCoreScriptExpressionMatcher.ForTemplate(),
            "job_x_add",
            "job_<job>_add",
        )
        // 未传入所属规则时，仍应通过模拟规则继续模板匹配，而不是直接判定为不匹配
        assertTrue(result is ParadoxMatchResult.LazyTemplateAwareMatch)
    }

    @Test
    fun testForTags_WithoutConfig_usesMockConfig() {
        val result = match(
            ParadoxCoreScriptExpressionMatcher.ForTags(),
            "flag1,flag2",
            "\$tags[country_flag]",
        )
        assertNotSame(ParadoxMatchResult.NotMatch, result)
        assertTrue(result.get())
    }

    @Test
    fun testForNameFormat_WithoutConfig_usesMockConfig() {
        val result = match(
            ParadoxCoreScriptExpressionMatcher.ForNameFormat(),
            "{<eater_adj>}",
            "name_format[empire]",
        )
        assertNotSame(ParadoxMatchResult.NotMatch, result)
        assertTrue(result.get())
    }
}
