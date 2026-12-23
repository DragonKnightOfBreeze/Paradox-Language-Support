package icu.windea.pls.test.issues

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.script.expression.ConflictingExpressionInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#142](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/142) 的回归测试。
 *
 * 在 Vic3 中，`var` 链接声明为 `type = both`，因此 `var:xxx` 同时可匹配 `scope_field` 与 `value_field`。在触发器上下文中，`alias[trigger:scope_field]` 与 `alias[trigger:value_field]` 均适用，`var:xxx` 块值会匹配多个规则，若块内容仍存在歧义则会触发冲突表达式检查。
 *
 * 原因：该歧义源于 `var` 链接本身（例如空块值），无法总在匹配阶段消除。若块内容仅匹配其中一个候选子句（例如仅包含触发器），冲突会由子句内容消解而不报错（参见 #284）。在效果上下文中仅适用 `scope_field`，因此不报冲突。
 *
 * @see icu.windea.pls.lang.inspections.script.expression.ConflictingExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue142Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/142")
        initConfigGroups(project, ParadoxGameType.Vic3)
        myFixture.enableInspections(ConflictingExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testVarInTrigger() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_triggers/test_trigger.test.txt")
        myFixture.configureByFile("issues/142/common/scripted_triggers/test_trigger.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testVarInEffect() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/test_effect.test.txt")
        myFixture.configureByFile("issues/142/common/scripted_effects/test_effect.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // TODO testVarWithArithmeticBlock - var:xxx = { arithmetic operations }
}
