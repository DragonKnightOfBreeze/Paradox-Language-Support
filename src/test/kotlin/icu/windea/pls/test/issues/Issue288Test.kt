package icu.windea.pls.test.issues

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.script.expression.UnresolvedExpressionInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#288](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/288) 的回归测试。
 *
 * 向已有数据对象注入内容时（如 EU5 中的 `INJECT:city = { build_time = 365 }`），插件仍要求目标定义的必填字段存在，并误报未解析表达式错误（`Cannot resolve value expression {...}`），而游戏内可正常注入。
 *
 * 原因：块匹配逻辑未正确保留惰性匹配的块候选，导致部分匹配的注入块被判定为不匹配。候选处理逻辑已抽离为独立服务，并调整为保留惰性匹配候选而不再对其重复校验块内容。
 *
 * @see icu.windea.pls.lang.inspections.script.expression.UnresolvedExpressionInspection
 * @see icu.windea.pls.lang.match.ParadoxMatchCandidateService.process
 * @see icu.windea.pls.lang.match.ParadoxMatchOccurrenceService.getChildOccurrences
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue288Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/288")
        initConfigGroups(project, ParadoxGameType.Eu5)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testInspection() {
        myFixture.enableInspections(UnresolvedExpressionInspection::class.java)

        markFileInfo(ParadoxGameType.Eu5, "common/location_ranks/issue_288_eu5.test.txt")
        myFixture.configureByFile("issues/288/common/location_ranks/issue_288_eu5.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
