package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.stubs.StubIndex
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.index.constraints.ParadoxLocalisationIndexConstraint
import icu.windea.pls.lang.search.ParadoxLocalisationSearch
import icu.windea.pls.lang.search.util.withConstraint
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 本地化受约束索引（[ParadoxLocalisationNameConstrainedIndex.ModifierIndex] 与 [ParadoxLocalisationNameConstrainedIndex.EventIndex]）的直接测试。
 *
 * @see ParadoxLocalisationNameConstrainedIndex
 * @see ParadoxLocalisationIndexConstraint
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationConstrainedIndexTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ModifierIndex

    @Test
    fun testModifierIndex_LowercasedKeysAndNonModifierExcluded() {
        configureMarkedFile("features/index/localisation/english/merchant_modifiers_l_english.test.yml")
        val scope = GlobalSearchScope.projectScope(project)

        val lowerElements = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationNameForModifier,
            "mod_wheat_price_mult",
            project,
            scope,
            ParadoxLocalisationProperty::class.java,
        )
        Assert.assertEquals(1, lowerElements.size)
        Assert.assertEquals("mod_wheat_price_mult", lowerElements.single().name)

        // 大写声明以小写键存入索引
        val upperViaLowerKey = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationNameForModifier,
            "mod_amber_trade_add",
            project,
            scope,
            ParadoxLocalisationProperty::class.java,
        )
        Assert.assertEquals(1, upperViaLowerKey.size)
        Assert.assertEquals("MOD_AMBER_TRADE_ADD", upperViaLowerKey.single().name)

        val upperDirect = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationNameForModifier,
            "MOD_AMBER_TRADE_ADD",
            project,
            scope,
            ParadoxLocalisationProperty::class.java,
        )
        Assert.assertTrue(upperDirect.isEmpty())

        // 非 mod_ 前缀条目不进入受约束索引
        val nonModifier = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationNameForModifier,
            "non_modifier_entry",
            project,
            scope,
            ParadoxLocalisationProperty::class.java,
        )
        Assert.assertTrue(nonModifier.isEmpty())
    }

    @Test
    fun testModifierIndex_SyncedLocalisationExcluded() {
        configureMarkedFile("features/index/localisation_synced/merchant_ledger/merchant_modifiers_synced_l_english.test.yml")
        val scope = GlobalSearchScope.projectScope(project)

        val elements = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationNameForModifier,
            "mod_synced_should_skip",
            project,
            scope,
            ParadoxLocalisationProperty::class.java,
        )
        Assert.assertTrue(elements.isEmpty())
    }

    @Test
    fun testModifierIndex_SearchWithConstraintIgnoreCase() {
        val file = configureMarkedFile("features/index/localisation/english/merchant_modifiers_l_english.test.yml")
        val selector = ParadoxLocalisationSearch.selector(project, file)
            .withSearchScope(GlobalSearchScope.projectScope(project))
            .withConstraint(ParadoxLocalisationIndexConstraint.Modifier)

        val hitFromMixedCase = ParadoxLocalisationSearch.searchNormal("MOD_Wheat_Price_Mult", selector).findFirst()
        Assert.assertNotNull(hitFromMixedCase)
        Assert.assertEquals("mod_wheat_price_mult", hitFromMixedCase!!.name)

        val hitFromLower = ParadoxLocalisationSearch.searchNormal("mod_amber_trade_add", selector).findFirst()
        Assert.assertNotNull(hitFromLower)
        Assert.assertEquals("MOD_AMBER_TRADE_ADD", hitFromLower!!.name)

        val allKeys = ParadoxLocalisationSearch.searchNormal(null, selector).findAll().map { it.name }.toSet()
        Assert.assertEquals(setOf("mod_wheat_price_mult", "MOD_AMBER_TRADE_ADD", "mod_pelts_desc"), allKeys)
    }

    // endregion

    // region EventIndex

    @Test
    fun testEventIndex_RegexMatchingAndExclusions() {
        configureMarkedFile("features/index/localisation/english/l_cluster_events_l_english.test.yml")
        val scope = GlobalSearchScope.projectScope(project)

        val indexedKeys = setOf("l_cluster.1.name", "l_cluster.10.desc", "l_cluster.sub.2")
        indexedKeys.forEach { key ->
            val elements = StubIndex.getElements(
                ChronicleIndexKeys.LocalisationNameForEvent,
                key,
                project,
                scope,
                ParadoxLocalisationProperty::class.java,
            )
            Assert.assertEquals("Expected $key to be indexed", 1, elements.size)
            Assert.assertEquals(key, elements.single().name)
        }

        // 无数字段与无点号条目不进入 Event 受约束索引
        listOf("l_cluster.parent_event.title", "plain_label").forEach { key ->
            val elements = StubIndex.getElements(
                ChronicleIndexKeys.LocalisationNameForEvent,
                key,
                project,
                scope,
                ParadoxLocalisationProperty::class.java,
            )
            Assert.assertTrue("Expected $key to be excluded from Event index", elements.isEmpty())
        }
    }

    @Test
    fun testEventIndex_SyncedLocalisationExcluded() {
        configureMarkedFile("features/index/localisation_synced/merchant_ledger/merchant_modifiers_synced_l_english.test.yml")
        val scope = GlobalSearchScope.projectScope(project)

        val elements = StubIndex.getElements(
            ChronicleIndexKeys.LocalisationNameForEvent,
            "l_cluster.99.name",
            project,
            scope,
            ParadoxLocalisationProperty::class.java,
        )
        Assert.assertTrue(elements.isEmpty())
    }

    @Test
    fun testEventIndex_SearchWithConstraintInferredFallback() {
        val file = configureMarkedFile("features/index/localisation/english/l_cluster_events_l_english.test.yml")
        val selector = ParadoxLocalisationSearch.selector(project, file)
            .withSearchScope(GlobalSearchScope.projectScope(project))
            .withConstraint(ParadoxLocalisationIndexConstraint.Event)

        // 命中受约束索引
        val directHit = ParadoxLocalisationSearch.searchNormal("l_cluster.1.name", selector).findFirst()
        Assert.assertNotNull(directHit)
        Assert.assertEquals("l_cluster.1.name", directHit!!.name)

        // 未命中受约束索引时，因 inferred = true 回退到常规 LocalisationName 索引
        val fallbackHit = ParadoxLocalisationSearch.searchNormal("l_cluster.parent_event.title", selector).findFirst()
        Assert.assertNotNull(fallbackHit)
        Assert.assertEquals("l_cluster.parent_event.title", fallbackHit!!.name)

        val fallbackAll = ParadoxLocalisationSearch.searchNormal(null, selector.distinct()).findAll().map { it.name }.toSet()
        Assert.assertEquals(
            setOf("l_cluster.1.name", "l_cluster.10.desc", "l_cluster.sub.2", "l_cluster.parent_event.title", "plain_label"),
            fallbackAll,
        )
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
