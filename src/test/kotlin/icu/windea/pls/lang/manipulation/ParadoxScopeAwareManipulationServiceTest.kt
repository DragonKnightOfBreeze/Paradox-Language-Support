package icu.windea.pls.lang.manipulation

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScopeAwareManipulationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScopeAwareManipulationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testWithinTriggerClause_insideScriptedTrigger() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/scope_aware.test.txt")
        val file = myFixture.configureByText(
            "scope_aware.test.txt",
            """
            my_trigger = {
                always = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val rootProp = file.properties().first()
        val alwaysProp = rootProp.properties().first()

        Assert.assertNull(ParadoxScopeAwareManipulationService.withinTriggerClause(rootProp))
        Assert.assertNull(ParadoxScopeAwareManipulationService.withinEffectClause(rootProp))
        Assert.assertNull(ParadoxScopeAwareManipulationService.withinTriggerOrEffectClause(rootProp))

        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinTriggerClause(alwaysProp))
        Assert.assertEquals(false, ParadoxScopeAwareManipulationService.withinEffectClause(alwaysProp))
        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinTriggerOrEffectClause(alwaysProp))
    }

    @Test
    fun testWithinEffectClause_insideScriptedEffect() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/scope_aware.test.txt")
        val file = myFixture.configureByText(
            "scope_aware.test.txt",
            """
            my_effect = {
                pass = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val passProp = file.properties().first().properties().first()

        Assert.assertEquals(false, ParadoxScopeAwareManipulationService.withinTriggerClause(passProp))
        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinEffectClause(passProp))
        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinTriggerOrEffectClause(passProp))
    }

    @Test
    fun testWithinTriggerAndEffectClause_nestedLimitInEffect() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/scope_aware_nested.test.txt")
        val file = myFixture.configureByText(
            "scope_aware_nested.test.txt",
            """
            my_effect = {
                if = {
                    limit = {
                        always = yes
                    }
                    pass = yes
                }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val ifProp = file.properties().first().properties().first()
        val limitProp = ifProp.properties().first { it.name == "limit" }
        val alwaysProp = limitProp.properties().first { it.name == "always" }

        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinTriggerClause(alwaysProp))
        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinEffectClause(alwaysProp))
        Assert.assertEquals(true, ParadoxScopeAwareManipulationService.withinTriggerOrEffectClause(alwaysProp))
    }

    @Test
    fun testReturnsNullWhenNoMatchedConfigs() {
        markFileInfo(ParadoxGameType.Stellaris, "common/unmatched_dir/scope_aware_none.test.txt")
        val file = myFixture.configureByText(
            "scope_aware_none.test.txt",
            """
            unknown_entry = {
                foo = bar
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val prop = file.properties().first()

        Assert.assertNull(ParadoxScopeAwareManipulationService.withinTriggerClause(prop))
        Assert.assertNull(ParadoxScopeAwareManipulationService.withinEffectClause(prop))
        Assert.assertNull(ParadoxScopeAwareManipulationService.withinTriggerOrEffectClause(prop))
    }
}
