package icu.windea.pls.config.match

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.delegated.CwtLocalisationCommandConfig
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigMatchService
 */
@RunWith(JUnit4::class)
class CwtConfigMatchServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() {
        markIntegrationTest()
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun processMatchedConfigsById_forLocalisationCommandConfig() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val expected = configGroup.localisationCommands["GetName"]
            ?: error("Expected localisation command 'GetName' in the Stellaris config")

        val matched = mutableListOf<CwtLocalisationCommandConfig>()
        CwtConfigMatchService.processMatchedConfigsById<CwtLocalisationCommandConfig>(expected.name, configGroup) {
            matched += it
            true
        }

        Assert.assertEquals(listOf(expected), matched)
    }
}
