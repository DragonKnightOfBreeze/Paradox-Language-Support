package icu.windea.pls.extensions.diagram

import com.intellij.diagram.DiagramBuilder
import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.SimpleColoredText
import com.intellij.ui.SimpleTextAttributes
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.extensions.diagram.provider.ParadoxDefinitionDiagramProvider
import icu.windea.pls.extensions.diagram.provider.ParadoxEventTreeDiagramProvider
import icu.windea.pls.extensions.diagram.provider.ParadoxTechTreeDiagramProvider
import icu.windea.pls.extensions.diagram.provider.StellarisEventTreeDiagramProvider
import icu.windea.pls.extensions.diagram.provider.StellarisTechTreeDiagramProvider
import icu.windea.pls.extensions.diagram.settings.ParadoxDiagramSettings
import icu.windea.pls.extensions.diagram.settings.StellarisEventTreeDiagramSettings
import icu.windea.pls.extensions.diagram.settings.StellarisTechTreeDiagramSettings
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * @see ParadoxDefinitionDiagramProvider
 * @see StellarisEventTreeDiagramProvider
 * @see StellarisTechTreeDiagramProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxEventTreeAndTechTreeDataModelTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val gameType = ParadoxGameType.Stellaris

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/diagram")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun showNodeBySettings_evaluatesSingleValueAndCollectionSettings() {
        val provider = StellarisEventTreeDiagramProvider()
        val dataModel = object : ParadoxDefinitionDiagramProvider.DataModel(project, null, provider) {
            override fun updateDataModel() {}

            override fun showNode(definition: ParadoxDefinitionElement, settings: ParadoxDiagramSettings.State): Boolean = true

            fun checkSingle(settings: Map<String, Boolean>, value: String?) = showNodeBySettings(settings, value)

            fun checkCollection(settings: Map<String, Boolean>, values: Collection<String>?) = showNodeBySettings(settings, values)
        }

        assertTrue(dataModel.checkSingle(mapOf("physics" to false), null))
        assertTrue(dataModel.checkSingle(mapOf("physics" to true), "physics"))
        assertFalse(dataModel.checkSingle(mapOf("physics" to false), "physics"))
        assertTrue(dataModel.checkSingle(mapOf("physics" to false), "society"))

        assertTrue(dataModel.checkCollection(mapOf("rare" to false), null))
        assertTrue(dataModel.checkCollection(mapOf("rare" to false), emptyList()))
        assertFalse(dataModel.checkCollection(mapOf("rare" to false, "dangerous" to true), listOf("rare", "dangerous")))
        assertTrue(dataModel.checkCollection(mapOf("rare" to true, "dangerous" to true), listOf("rare")))
    }

    @Test
    fun eventTreeDataModel_showNode_filtersByTypeAndAttributeSettings() {
        val provider = StellarisEventTreeDiagramProvider()
        val dataModel = StellarisEventTreeDiagramProvider.DataModel(project, null, provider)
        val file = configureEventsFile(
            """
            namespace = diag_test
            country_event = {
                id = diag_test.1
                hide_window = yes
            }
            """.trimIndent(),
        )
        val eventDef = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java)
            .first { it.name == "country_event" }
        val settings = StellarisEventTreeDiagramSettings.State()

        assertTrue(invokeShowNode(dataModel, eventDef, settings))

        settings.type["country"] = false
        assertFalse(invokeShowNode(dataModel, eventDef, settings))

        settings.type["country"] = true
        settings.attribute["hidden"] = false
        assertFalse(invokeShowNode(dataModel, eventDef, settings))
    }

    @Test
    fun techTreeDataModel_showNode_filtersByAreaAndTierSettings() {
        val techVFile = myFixture.copyFileToProject(
            "features/diagram/common/technology/00_technology.txt",
            "common/technology/00_technology.txt",
        )
        techVFile.injectFileInfo(gameType, "common/technology/00_technology.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val techFile = PsiManager.getInstance(project).findFile(techVFile)!!
        val techDef = PsiTreeUtil.findChildrenOfType(techFile, ParadoxScriptProperty::class.java)
            .first { it.name == "tech_diagram_test" }

        val provider = StellarisTechTreeDiagramProvider()
        val dataModel = StellarisTechTreeDiagramProvider.DataModel(project, null, provider)
        val settings = StellarisTechTreeDiagramSettings.State()

        assertTrue(invokeShowNode(dataModel, techDef, settings))

        settings.area["physics"] = false
        assertFalse(invokeShowNode(dataModel, techDef, settings))

        settings.area["physics"] = true
        settings.tier["tier_1"] = false
        assertFalse(invokeShowNode(dataModel, techDef, settings))
    }

    @Test
    fun eventAndTechTreeElementManagers_exposeIconsAndTypeItemNames() {
        val eventProvider = StellarisEventTreeDiagramProvider()
        val techProvider = StellarisTechTreeDiagramProvider()
        val builder = Proxy.newProxyInstance(
            DiagramBuilder::class.java.classLoader,
            arrayOf(DiagramBuilder::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getProject" -> project
                "getProvider" -> eventProvider
                else -> null
            }
        } as DiagramBuilder

        val eventManager = eventProvider.elementManager
        @Suppress("DialogTitleCapitalization")
        val propText = SimpleColoredText("picture = none", SimpleTextAttributes.REGULAR_ATTRIBUTES)
        val typeItem = ParadoxEventTreeDiagramProvider.Items.Type("event")
        val propItem = ParadoxEventTreeDiagramProvider.Items.Property(propText)

        assertSame(ChronicleIcons.Nodes.Type, eventManager.getItemIcon(null, typeItem, builder))
        assertSame(ChronicleIcons.Nodes.Property, eventManager.getItemIcon(null, propItem, builder))
        assertNull(eventManager.getItemIcon(null, Any(), builder))
        assertEquals("event", eventManager.getItemName(null, typeItem, builder)?.toString())
        assertSame(propText, eventManager.getItemName(null, propItem, builder))
        assertEquals(eventProvider.presentableName, eventManager.getEditorTitle(null, mutableListOf()))
        assertNull(eventManager.getNodeTooltip(null))

        val techManager = techProvider.elementManager
        val techTypeItem = ParadoxTechTreeDiagramProvider.Items.Type("technology")
        assertSame(ChronicleIcons.Nodes.Type, techManager.getItemIcon(null, techTypeItem, builder))
        assertEquals("technology", techManager.getItemName(null, techTypeItem, builder)?.toString())
    }

    @Test
    fun eventAndTechTreeDataModels_exposeModificationTrackers() {
        val eventProvider = StellarisEventTreeDiagramProvider()
        val techProvider = StellarisTechTreeDiagramProvider()

        val eventModel = StellarisEventTreeDiagramProvider.DataModel(project, null, eventProvider)
        val techModel = StellarisTechTreeDiagramProvider.DataModel(project, null, techProvider)

        assertNotNull(eventModel.modificationTracker)
        assertNotNull(techModel.modificationTracker)
    }

    private fun configureEventsFile(text: String): ParadoxScriptFile {
        val vFile = myFixture.addFileToProject("events/diagram_test_events.txt", text).virtualFile
        vFile.injectFileInfo(gameType, "events/diagram_test_events.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        return PsiManager.getInstance(project).findFile(vFile) as ParadoxScriptFile
    }

    private fun invokeShowNode(
        dataModel: ParadoxDefinitionDiagramProvider.DataModel,
        definition: ParadoxDefinitionElement,
        settings: ParadoxDiagramSettings.State,
    ): Boolean {
        val method = dataModel::class.java.getDeclaredMethod(
            "showNode",
            ParadoxDefinitionElement::class.java,
            ParadoxDiagramSettings.State::class.java,
        )
        method.isAccessible = true
        return method.invoke(dataModel, definition, settings) as Boolean
    }
}
