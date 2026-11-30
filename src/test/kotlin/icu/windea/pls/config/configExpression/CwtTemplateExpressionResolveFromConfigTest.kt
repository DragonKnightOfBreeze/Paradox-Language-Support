package icu.windea.pls.config.configExpression

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 覆盖 [CwtTemplateExpression.resolveFromConfig] 的三种来源：普通模板规则、修正规则，以及非模板规则。
 *
 * @see CwtTemplateExpression
 * @see CwtValueConfig.mock
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtTemplateExpressionResolveFromConfigTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testResolveFromConfig_TemplateConfig() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val config = CwtValueConfig.mock(configGroup, "job_<job>_add")
        assertEquals(CwtDataTypes.Template, config.configExpression.type)

        val templateExpression = CwtTemplateExpression.resolveFromConfig(config)
        assertNotNull(templateExpression)
        assertEquals("job_<job>_add", templateExpression!!.expressionString)
    }

    @Test
    fun testResolveFromConfig_NonTemplateConfig_returnsNull() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val config = CwtValueConfig.mock(configGroup, "value[foo]")
        assertEquals(CwtDataTypes.Value, config.configExpression.type)

        assertNull(CwtTemplateExpression.resolveFromConfig(config))
    }

    @Test
    fun testResolveFromConfig_ModifierConfig_usesModifierTemplate() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val modifier = configGroup.modifiers.values.firstOrNull { it.template.expressionString.isNotEmpty() }
        assertNotNull("Expected a template modifier in built-in Stellaris configs", modifier)

        val templateExpression = CwtTemplateExpression.resolveFromConfig(modifier!!)
        assertNotNull(templateExpression)
        assertEquals(modifier.template, templateExpression)
    }
}
