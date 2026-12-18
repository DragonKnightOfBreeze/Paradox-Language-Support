package icu.windea.pls.lang.actions

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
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
 * @see ParadoxQualifiedNameProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxQualifiedNameProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxQualifiedNameProvider()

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
    fun testScriptedVariableAndPropertyAndDefinition() {
        markFileInfo(ParadoxGameType.Stellaris, "events/qn_events.test.txt")
        val file = myFixture.configureByText(
            "qn_events.test.txt",
            """
            @my_var = 10
            event = {
                id = foo.1
            }
            plain_prop = 20
            """.trimIndent()
        ) as ParadoxScriptFile

        val scriptedVar = file.block!!.scriptedVariableList.first()
        Assert.assertEquals(scriptedVar, provider.adjustElementToCopy(scriptedVar.scriptedVariableName))
        Assert.assertEquals("my_var", provider.getQualifiedName(scriptedVar))

        val props = file.properties().toList()
        val eventProp = props[0]
        // Event definition has name_field = "id", so qualifiedName returns definition name `foo.1` rather than property key `event`
        Assert.assertEquals(eventProp, provider.adjustElementToCopy(eventProp.propertyKey))
        Assert.assertEquals("foo.1", provider.getQualifiedName(eventProp))

        val plainProp = props[1]
        Assert.assertEquals(plainProp, provider.adjustElementToCopy(plainProp.propertyKey))
        Assert.assertEquals("plain_prop", provider.getQualifiedName(plainProp))

        Assert.assertNull(provider.adjustElementToCopy(file))
        Assert.assertNull(provider.getQualifiedName(file))
        Assert.assertNull(provider.qualifiedNameToElement("foo.1", project))
    }

    @Test
    fun testLocalisationProperty() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/qn_l_english.test.yml")
        val locFile = myFixture.configureByText(
            "qn_l_english.test.yml",
            """
            l_english:
             my_loc_key: "Hello"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val locProp = locFile.properties.first()

        Assert.assertEquals(locProp, provider.adjustElementToCopy(locProp.propertyKey))
        Assert.assertEquals("my_loc_key", provider.getQualifiedName(locProp))
    }
}
