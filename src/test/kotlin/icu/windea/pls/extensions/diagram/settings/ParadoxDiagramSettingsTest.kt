package icu.windea.pls.extensions.diagram.settings

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.xmlb.annotations.XMap
import icu.windea.pls.lang.util.ParadoxTechnologyManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDiagramSettings
 * @see StellarisTechTreeDiagramSettings
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDiagramSettingsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun retainSettings_preservesExistingDefaultsNewAndDropsStale() {
        val settings = object : ParadoxDiagramSettings<TestState>(project, TestState(), ParadoxGameType.Stellaris) {
            override val id = "test.diagram"
            override val groupName = "Test"
            override val groupBuilder: com.intellij.ui.dsl.builder.Panel.() -> Unit = {}

            fun retain(keys: Collection<String>) {
                state.items.retainSettings(keys)
            }
        }
        settings.state.items["kept_false"] = false
        settings.state.items["kept_true"] = true
        settings.state.items["stale"] = false

        settings.retain(listOf("kept_false", "kept_true", "new_key"))

        Assert.assertEquals(
            linkedMapOf("kept_false" to false, "kept_true" to true, "new_key" to true),
            settings.state.items,
        )
    }

    @Test
    fun stellarisTechTree_groupBuilder_retainsAreaAndAttributeSeparately() {
        val settings = StellarisTechTreeDiagramSettings(project)
        val expectedAreas = ParadoxTechnologyManager.Stellaris.getAllResearchAreas()
        val expectedAttributes = ParadoxTechnologyManager.Stellaris.getAllAttributes(ParadoxGameType.Stellaris)
        Assert.assertTrue("Expected non-empty research areas in Stellaris config group", expectedAreas.isNotEmpty())
        Assert.assertTrue("Expected non-empty tech attributes in Stellaris config group", expectedAttributes.isNotEmpty())

        settings.state.area["physics"] = false
        settings.state.area["stale_area"] = true
        val sampleAttribute = expectedAttributes.first()
        settings.state.attribute[sampleAttribute] = false
        settings.state.attribute["stale_attribute"] = true

        panel {
            settings.groupBuilder(this)
        }

        Assert.assertEquals(expectedAreas, settings.state.area.keys)
        Assert.assertEquals(false, settings.state.area["physics"])
        Assert.assertFalse(settings.state.area.containsKey("stale_area"))

        Assert.assertEquals(expectedAttributes, settings.state.attribute.keys)
        Assert.assertEquals(false, settings.state.attribute[sampleAttribute])
        Assert.assertFalse(settings.state.attribute.containsKey("stale_attribute"))
    }

    private class TestState : ParadoxDiagramSettings.State() {
        override var scopeType by string()

        @get:XMap
        var items by linkedMap<String, Boolean>()
    }
}
