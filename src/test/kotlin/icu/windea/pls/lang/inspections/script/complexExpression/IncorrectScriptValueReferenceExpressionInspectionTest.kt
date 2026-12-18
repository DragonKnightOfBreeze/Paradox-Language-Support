package icu.windea.pls.lang.inspections.script.complexExpression

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.lang.resolve.complexExpression.ParadoxScriptValueReferenceExpression
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectScriptValueReferenceExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectScriptValueReferenceExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val inspection = IncorrectScriptValueReferenceExpressionInspection()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun isAvailableForConfig_matchesOnlyScriptValueReference() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val method = IncorrectScriptValueReferenceExpressionInspection::class.java.getDeclaredMethod(
            "isAvailableForConfig",
            icu.windea.pls.config.config.CwtMemberConfig::class.java,
        ).apply { isAccessible = true }

        val svConfig = CwtValueConfig.mock(configGroup, "\$script_value_reference")
        val valueFieldConfig = CwtValueConfig.mock(configGroup, "value_field")
        val intConfig = CwtValueConfig.mock(configGroup, "int")

        assertTrue(method.invoke(inspection, svConfig) as Boolean)
        assertFalse(method.invoke(inspection, valueFieldConfig) as Boolean)
        assertFalse(method.invoke(inspection, intConfig) as Boolean)
    }

    @Test
    fun validAndCurrentDispatchContract_noUnexpectedHighlights() {
        markFileInfo(ParadoxGameType.Stellaris, "common/script_values/00_values.txt")
        myFixture.configureByText("00_values.txt", "my_sv = { base = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            item_1 = {
                script_value_prop = my_sv
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun malformedPipeSyntax_detectedOnResolvedExpression() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val malformed = ParadoxScriptValueReferenceExpression.resolve("my_sv|bad|", null, configGroup)!!
        val errors = malformed.getAllErrors()
        assertEquals(1, errors.size)
        assertEquals(
            icu.windea.pls.ChronicleBundle.message("complexExpression.malformedScriptValueReferenceExpression", "my_sv|bad|"),
            errors.single().description,
        )
    }
}
