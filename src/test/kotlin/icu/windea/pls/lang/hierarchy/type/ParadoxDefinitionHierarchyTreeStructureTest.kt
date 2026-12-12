package icu.windea.pls.lang.hierarchy.type

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.policies.ParadoxHierarchyGroupingPolicy.EventTree
import icu.windea.pls.model.policies.ParadoxHierarchyGroupingPolicy.TechTree
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.lang.hierarchy.type.ParadoxDefinitionHierarchyNodeType as NodeType
import icu.windea.pls.lang.hierarchy.type.ParadoxDefinitionHierarchyType as Type

/**
 * @see ParadoxDefinitionHierarchyTreeStructure
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionHierarchyTreeStructureTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldEventGrouping = EventTree.Type
    private var oldTechGrouping = TechTree.Tier

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        val state = ChronicleSettings.getInstance().state.hierarchy
        oldEventGrouping = state.eventTreeGrouping
        oldTechGrouping = state.techTreeGrouping
    }

    @After
    fun doTearDown() {
        val state = ChronicleSettings.getInstance().state.hierarchy
        state.eventTreeGrouping = oldEventGrouping
        state.techTreeGrouping = oldTechGrouping
        clearIntegrationTest()
    }

    // region Type and Subtype Hierarchies

    @Test
    fun typeAndSubtypes_buildsSubtypeNoSubtypeAndDefinitionChildren() {
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            plain_item = { hp = 1 }
            special_item = { is_special = yes hp = 2 }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val plainProp = file.findElementAt(file.text.indexOf("plain_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val typeConfig = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris).types.getValue("test_item")
        val typeElement = typeConfig.pointer.element!!

        val typeBase = ParadoxDefinitionHierarchyNodeDescriptor(project, null, typeElement, false, typeConfig.name, Type.Type, NodeType.Type)
        val typeTree = ParadoxDefinitionHierarchyTreeStructure(project, typeBase, plainProp, typeConfig, Type.Type)
        val typeChildren = typeTree.getChildElements(typeBase).map { (it as ParadoxDefinitionHierarchyNodeDescriptor).name }
        assertEquals(listOf("plain_item", "special_item"), typeChildren.sorted())

        val subBase = ParadoxDefinitionHierarchyNodeDescriptor(project, null, typeElement, false, typeConfig.name, Type.TypeAndSubtypes, NodeType.Type)
        val subTree = ParadoxDefinitionHierarchyTreeStructure(project, subBase, plainProp, typeConfig, Type.TypeAndSubtypes)
        val groupDescriptors = subTree.getChildElements(subBase).map { it as ParadoxDefinitionHierarchyNodeDescriptor }
        val specialGroup = groupDescriptors.single { it.nodeType == NodeType.Subtype && it.name == "special" }
        val noSubtypeGroup = groupDescriptors.single { it.nodeType == NodeType.NoSubtype }

        val specialDefs = subTree.getChildElements(specialGroup).map { (it as ParadoxDefinitionHierarchyNodeDescriptor).name }
        val noSubtypeDefs = subTree.getChildElements(noSubtypeGroup).map { (it as ParadoxDefinitionHierarchyNodeDescriptor).name }
        assertEquals(listOf("special_item"), specialDefs)
        assertEquals(listOf("plain_item"), noSubtypeDefs)
    }

    // endregion

    // region Event Tree and Tech Tree Hierarchies

    @Test
    fun eventTree_groupedByEventTypeAndNestedInvocations() {
        markRootDirectory("features/navigation_usages")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        ChronicleSettings.getInstance().state.hierarchy.eventTreeGrouping = EventTree.Type

        markFileInfo(ParadoxGameType.Stellaris, "events/00_test_events.txt")
        val file = myFixture.configureByText(
            "00_test_events.txt",
            """
            namespace = test_ev
            country_event = {
                id = test_ev.1
                immediate = {
                    country_event = { id = test_ev.2 }
                }
            }
            country_event = {
                id = test_ev.2
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val ev1 = file.findElementAt(file.text.indexOf("country_event"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val eventTypeConfig = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris).types.getValue("event")
        val typeElement = eventTypeConfig.pointer.element!!

        val base = ParadoxDefinitionHierarchyNodeDescriptor(project, null, typeElement, false, eventTypeConfig.name, Type.EventTreeInvoked, NodeType.Type)
        val tree = ParadoxDefinitionHierarchyTreeStructure(project, base, ev1, eventTypeConfig, Type.EventTreeInvoked)

        val eventTypeGroups = tree.getChildElements(base).map { it as ParadoxDefinitionHierarchyNodeDescriptor }
        val countryGroup = eventTypeGroups.firstOrNull { it.nodeType == NodeType.EventType && it.name == "country" }
        assertNotNull(countryGroup)

        val countryDefs = tree.getChildElements(countryGroup!!).map { it as ParadoxDefinitionHierarchyNodeDescriptor }
        val ev1Node = countryDefs.single { it.name == "test_ev.1" }
        val invokedNodes = tree.getChildElements(ev1Node).map { (it as ParadoxDefinitionHierarchyNodeDescriptor).name }
        assertEquals(listOf("test_ev.2"), invokedNodes)
    }

    @Test
    fun techTree_groupedByTierAndNestedPrerequisites() {
        markRootDirectory("features/navigation_usages")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        ChronicleSettings.getInstance().state.hierarchy.techTreeGrouping = TechTree.Tier

        markFileInfo(ParadoxGameType.Stellaris, "common/technology/tier/00_tiers.txt")
        myFixture.configureByText("00_tiers.txt", "1 = { previously_unlocked = 0 }")
        markFileInfo(ParadoxGameType.Stellaris, "common/technology/00_techs.txt")
        val techFile = myFixture.configureByText(
            "00_techs.txt",
            """
            tech_root = {
                tier = 1
                area = physics
                category = { field_manipulation }
            }
            tech_child = {
                tier = 1
                area = physics
                category = { field_manipulation }
                prerequisites = { "tech_root" }
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val childTech = techFile.findElementAt(techFile.text.indexOf("tech_child"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val techTypeConfig = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris).types.getValue("technology")
        val typeElement = techTypeConfig.pointer.element!!

        val base = ParadoxDefinitionHierarchyNodeDescriptor(project, null, typeElement, false, techTypeConfig.name, Type.TechTreePre, NodeType.Type)
        val tree = ParadoxDefinitionHierarchyTreeStructure(project, base, childTech, techTypeConfig, Type.TechTreePre)

        val tierNodes = tree.getChildElements(base).map { it as ParadoxDefinitionHierarchyNodeDescriptor }
        val tier1Node = tierNodes.single { it.nodeType == NodeType.TechTier && it.name == "1" }
        val techNodes = tree.getChildElements(tier1Node).map { it as ParadoxDefinitionHierarchyNodeDescriptor }
        val childNode = techNodes.single { it.name == "tech_child" }
        val preNodes = tree.getChildElements(childNode).map { (it as ParadoxDefinitionHierarchyNodeDescriptor).name }
        assertEquals(listOf("tech_root"), preNodes)

        ChronicleSettings.getInstance().state.hierarchy.techTreeGrouping = TechTree.Area
        val areaBase = ParadoxDefinitionHierarchyNodeDescriptor(project, null, typeElement, false, techTypeConfig.name, Type.TechTreePost, NodeType.Type)
        val areaTree = ParadoxDefinitionHierarchyTreeStructure(project, areaBase, childTech, techTypeConfig, Type.TechTreePost)
        val areaNodes = areaTree.getChildElements(areaBase).map { it as ParadoxDefinitionHierarchyNodeDescriptor }
        assertTrue(areaNodes.any { it.nodeType == NodeType.TechArea && it.name == "physics" })
    }

    // endregion
}
