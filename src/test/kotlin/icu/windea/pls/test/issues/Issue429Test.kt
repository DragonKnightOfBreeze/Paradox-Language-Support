package icu.windea.pls.test.issues

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.script.common.UnusedParameterInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#429](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/429) 的回归测试。
 *
 * 在参数化 scripted effect 中，未使用参数检查会将所有传入参数误报为“已设置但未使用”，尽管定义内部实际读取了这些参数，而必填参数检测仍正常。
 *
 * 原因：参数支持工厂通过 `context.name` 获取定义名，但当定义为注入形式（如 `REPLACE_OR_CREATE:x = {...}`）时，`context.name` 是注入键而非定义名，应改用 `definitionInfo.name`。该问题属于定义注入相关缺陷，并非回归。
 *
 * @see icu.windea.pls.lang.inspections.script.common.UnusedParameterInspection
 * @see icu.windea.pls.lang.resolve.util.ParadoxParameterSupportFactory.resolveParameterForDefinition
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue429Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/429")
        initConfigGroups(project, ParadoxGameType.Vic3)
        myFixture.enableInspections(UnusedParameterInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region declared normally

    // e.g., `com_change_and_clamp_variable = {...}`

    @Test
    fun testInspection_UsedParametersInScriptedEffect() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_Injected() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_Nested() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_NestedAndInjected() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested_and_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested_and_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_Injected_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_injected.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_Nested_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffect_NestedAndInjected_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested_and_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested_and_injected.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion

    // region declared by definition injection

    // e.g., `REPLACE_OR_CREATE:com_change_and_clamp_variable = {...}`

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_Injected() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_Nested() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_NestedAndInjected() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested_and_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested_and_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_Injected_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_injected.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_Nested_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_UsedParametersInScriptedEffectFromInjection_NestedAndInjected_Failed() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/00_test_declaration_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/00_test_declaration_injected.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/01_test_caller_nested_and_injected.txt")
        myFixture.configureByFile("issues/429/common/scripted_effects/01_test_caller_nested_and_injected.failed.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion
}
