@file:Suppress("DEPRECATION")

package icu.windea.pls.lang.navigation

import com.intellij.ide.actions.searcheverywhere.FoundItemDescriptor
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.psi.PsiElement
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestActionEvent
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.core.navigation.NavigationElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTargetByTextSearchContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTargetByTextSearchContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldEnabled = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val nav = ChronicleSettings.getInstance().state.navigation
        oldEnabled = nav.seForTargetsByText
        nav.seForTargetsByText = true
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.navigation.seForTargetsByText = oldEnabled
        clearIntegrationTest()
    }

    @Test
    fun factoryAndMetadata_reflectsSettingsAndDefaults() {
        val factory = ParadoxTargetByTextSearchContributor.Factory()
        assertTrue(factory.isAvailable(project))

        ChronicleSettings.getInstance().state.navigation.seForTargetsByText = false
        assertFalse(factory.isAvailable(project))

        val event = TestActionEvent.createTestEvent(SimpleDataContext.getProjectContext(project))
        val contributor = factory.createContributor(event)
        assertEquals(ParadoxTargetByTextSearchContributor.PROVIDER_ID, contributor.searchProviderId)
        assertEquals(2000, contributor.sortWeight)
        assertTrue(contributor.showInFindResults())
        assertTrue(contributor.isShownInSeparateTab)
        assertTrue(contributor.groupName.isNotBlank())
        assertTrue(contributor.advertisement.isNotBlank())
    }

    @Test
    fun fetchWeightedElements_blankPattern_producesNothing() {
        val event = TestActionEvent.createTestEvent(SimpleDataContext.getProjectContext(project))
        val contributor = ParadoxTargetByTextSearchContributor(event)
        val collected = mutableListOf<FoundItemDescriptor<PsiElement>>()
        contributor.fetchWeightedElements("   ", EmptyProgressIndicator()) {
            collected += it
            true
        }
        assertTrue(collected.isEmpty())
    }

    @Test
    fun fetchWeightedElements_matchesLocalisationTextAndWrapsInNavigationElement() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "target_by_text_item = { hp = 1 }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n target_by_text_item: \"UniqueSearchPhrase\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val event = TestActionEvent.createTestEvent(SimpleDataContext.getProjectContext(project))
        val contributor = ParadoxTargetByTextSearchContributor(event)
        val collected = mutableListOf<FoundItemDescriptor<PsiElement>>()
        contributor.fetchWeightedElements("UniqueSearchPhrase", EmptyProgressIndicator()) {
            collected += it
            true
        }

        assertTrue(collected.isNotEmpty())
        assertTrue(collected.all { it.item is NavigationElement })
    }
}
