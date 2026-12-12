package icu.windea.pls.extensions.diagram

import com.intellij.diagram.DiagramCategory
import com.intellij.ui.SimpleColoredText
import com.intellij.ui.SimpleTextAttributes
import icu.windea.pls.extensions.diagram.provider.ParadoxEventTreeDiagramProvider
import icu.windea.pls.extensions.diagram.provider.ParadoxTechTreeDiagramProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see OrderedDiagramNodeContentManager
 */
@RunWith(JUnit4::class)
class OrderedDiagramNodeContentManagerTest {
    @Test
    fun setCategoryEnabled_preservesDeclaredCategoryOrder() {
        val manager = ParadoxEventTreeDiagramProvider.NodeContentManager()
        val typeCat = ParadoxEventTreeDiagramProvider.Categories.Type
        val propCat = ParadoxEventTreeDiagramProvider.Categories.Properties
        val nameCat = ParadoxEventTreeDiagramProvider.Categories.PresentableName

        assertTrue(manager.getEnabledCategories().isEmpty())
        assertFalse(manager.isCategoryEnabled(typeCat))
        assertFalse(manager.isCategoryEnabled(nameCat))

        manager.setCategoryEnabled(nameCat, true)
        manager.setCategoryEnabled(propCat, true)
        manager.setCategoryEnabled(typeCat, true)

        assertEquals(listOf<DiagramCategory>(typeCat, propCat, nameCat), manager.getEnabledCategories().toList())

        manager.setCategoryEnabled(propCat, false)
        assertFalse(manager.isCategoryEnabled(propCat))
        assertEquals(listOf<DiagramCategory>(typeCat, nameCat), manager.getEnabledCategories().toList())
    }

    @Test
    fun isInCategory_mapsProviderItemsToDeclaredCategories() {
        val manager = ParadoxTechTreeDiagramProvider.NodeContentManager()
        val categories = ParadoxTechTreeDiagramProvider.Categories
        @Suppress("DialogTitleCapitalization")
        val propItem = ParadoxTechTreeDiagramProvider.Items.Property(
            SimpleColoredText("cost = 100", SimpleTextAttributes.REGULAR_ATTRIBUTES)
        )
        val model = ParadoxDefinitionDiagramNodeModel(
            title = "tech_test",
            typeText = "technology",
            presentableName = "Test",
            subtypes = emptySet(),
            properties = emptyList(),
        )

        assertTrue(manager.isInCategory(null, ParadoxTechTreeDiagramProvider.Items.Type("technology"), categories.Type, null))
        assertFalse(manager.isInCategory(null, ParadoxTechTreeDiagramProvider.Items.Type("technology"), categories.Properties, null))
        assertTrue(manager.isInCategory(null, propItem, categories.Properties, null))
        assertTrue(manager.isInCategory(null, ParadoxTechTreeDiagramProvider.Items.PresentableName("Test"), categories.PresentableName, null))
        assertTrue(manager.isInCategory(null, ParadoxTechTreeDiagramProvider.Items.Presentation(model), categories.Presentation, null))
        assertTrue(manager.isInCategory(null, Any(), categories.Type, null))
    }
}
