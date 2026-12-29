package icu.windea.pls.lang.index

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.lang.index.constraints.ParadoxDefinitionIndexConstraint
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.search.util.withConstraint
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 定义受约束索引（[ParadoxDefinitionConstrainedIndex] 全部 5 个实现）的直接测试。
 *
 * @see ParadoxDefinitionConstrainedIndex
 * @see ParadoxDefinitionIndexConstraint
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionConstrainedIndexTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region EconomicCategoryIndex

    @Test
    fun testEconomicCategoryIndex_StellarisIndexed() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/economic_categories/00_economic_categories.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForEconomicCategory, file.virtualFile, project)
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("merchant_trade_guild", "yoitsu_harvest"), allInfos.map { it.name }.toSet())
        Assert.assertTrue(allInfos.all { it.type == "economic_category" && it.gameType == ParadoxGameType.Stellaris })
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("merchant_trade_guild")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("yoitsu_harvest", "economic_category")])
        // 大小写敏感
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("MERCHANT_TRADE_GUILD")])
    }

    @Test
    fun testEconomicCategoryIndex_Vic3Excluded() {
        val file = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/economic_categories/00_economic_categories.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForEconomicCategory, file.virtualFile, project)
        Assert.assertTrue("economic_category should not be indexed for Vic3: $fileData", fileData.isEmpty())
    }

    @Test
    fun testEconomicCategoryIndex_NonMatchingTypeExcluded() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/00_ledgers.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForEconomicCategory, file.virtualFile, project)
        Assert.assertTrue(fileData.isEmpty())
    }

    @Test
    fun testEconomicCategoryIndex_SearchWithConstraint() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/economic_categories/00_economic_categories.txt")
        val selector = ParadoxDefinitionSearch.selector(project, file)
            .withSearchScope(GlobalSearchScope.projectScope(project))
            .withConstraint(ParadoxDefinitionIndexConstraint.EconomicCategory)

        val result = ParadoxDefinitionSearch.searchProperty("merchant_trade_guild", "economic_category", selector).findFirst()
        Assert.assertNotNull(result)
        Assert.assertEquals("merchant_trade_guild", result!!.name)
        Assert.assertNull(ParadoxDefinitionSearch.searchProperty("MERCHANT_TRADE_GUILD", "economic_category", selector).findFirst())
    }

    // endregion

    // region TextColorIndex

    @Test
    fun testTextColorIndex_CaseSensitive() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/text_colors/00_text_colors.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextColor, file.virtualFile, project)
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("GoldWheat", "amber"), allInfos.map { it.name }.toSet())
        Assert.assertTrue(allInfos.all { it.type == "text_color" })

        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("GoldWheat")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("GoldWheat", "text_color")])
        // 大小写敏感，小写键不存在
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("goldwheat")])
    }

    @Test
    fun testTextColorIndex_Vic3AlsoIndexed() {
        val file = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/text_colors/00_text_colors.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextColor, file.virtualFile, project)
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("GoldWheat", "amber"), allInfos.map { it.name }.toSet())
        Assert.assertTrue(allInfos.all { it.gameType == ParadoxGameType.Vic3 })
    }

    @Test
    fun testTextColorIndex_NonMatchingTypeExcluded() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/00_ledgers.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextColor, file.virtualFile, project)
        Assert.assertTrue(fileData.isEmpty())
    }

    // endregion

    // region TextIconIndex

    @Test
    fun testTextIconIndex_Vic3Indexed() {
        val file = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/text_icons/00_text_icons.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextIcon, file.virtualFile, project)
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("wheat_icon", "Trenni_Icon"), allInfos.map { it.name }.toSet())
        Assert.assertTrue(allInfos.all { it.type == "text_icon" && it.gameType == ParadoxGameType.Vic3 })

        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("Trenni_Icon")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("wheat_icon", "text_icon")])
        // 大小写敏感
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("trenni_icon")])
    }

    @Test
    fun testTextIconIndex_StellarisExcluded() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/text_icons/00_text_icons.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextIcon, file.virtualFile, project)
        Assert.assertTrue("text_icon should not be indexed for Stellaris: $fileData", fileData.isEmpty())
    }

    // endregion

    // region TextFormatIndex

    @Test
    fun testTextFormatIndex_Vic3IndexedIgnoreCase() {
        val file = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/text_formats/00_text_formats.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextFormat, file.virtualFile, project)
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        // 索引信息本身保留原始大小写
        Assert.assertEquals(setOf("MerchantTitle", "GOLD_VALUE"), allInfos.map { it.name }.toSet())
        Assert.assertTrue(allInfos.all { it.type == "text_format" && it.gameType == ParadoxGameType.Vic3 })

        // name key 和 nameTypeKey 以小写存储
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("merchanttitle")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("gold_value", "text_format")])
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("MerchantTitle")])
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("GOLD_VALUE")])
    }

    @Test
    fun testTextFormatIndex_StellarisExcluded() {
        val file = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/text_formats/00_text_formats.txt")

        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionForTextFormat, file.virtualFile, project)
        Assert.assertTrue("text_format should not be indexed for Stellaris: $fileData", fileData.isEmpty())
    }

    @Test
    fun testTextFormatIndex_SearchWithConstraintIgnoreCase() {
        val file = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/text_formats/00_text_formats.txt")
        val selector = ParadoxDefinitionSearch.selector(project, file)
            .withSearchScope(GlobalSearchScope.projectScope(project))
            .withConstraint(ParadoxDefinitionIndexConstraint.TextFormat)

        val result = ParadoxDefinitionSearch.searchProperty("merchanttitle", "text_format", selector).findFirst()
        Assert.assertNotNull(result)
        Assert.assertEquals("MerchantTitle", result!!.name)

        val upperResult = ParadoxDefinitionSearch.searchProperty("gold_value", "text_format", selector).findFirst()
        Assert.assertNotNull(upperResult)
        Assert.assertEquals("GOLD_VALUE", upperResult!!.name)
    }

    // endregion

    // region LocalisationIconResolvableIndex

    @Test
    fun testLocalisationIconResolvableIndex_StellarisTypes() {
        Assert.assertEquals(
            "paradox.definition.index.localisationIconResolvable",
            ChronicleIndexKeys.DefinitionForLocalisationIconResolvable.name,
        )

        val spritesFile = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/sprites/00_sprites.txt")
        val jobsFile = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/jobs/00_jobs.txt")
        val resourcesFile = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/resources/00_resources.txt")
        val ledgersFile = configureMarkedFile(ParadoxGameType.Stellaris, "features/index/common/merchant_wolf/00_ledgers.txt")

        val index = FileBasedIndex.getInstance()
        val spriteInfos = index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, spritesFile.virtualFile, project)[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("GFX_wheat_bag", "GFX_text_coin"), spriteInfos.map { it.name }.toSet())

        val jobInfos = index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, jobsFile.virtualFile, project)[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("merchant_appraiser"), jobInfos.map { it.name }.toSet())

        val resourceInfos = index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, resourcesFile.virtualFile, project)[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("trenni_coin"), resourceInfos.map { it.name }.toSet())

        val ledgerData = index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, ledgersFile.virtualFile, project)
        Assert.assertTrue(ledgerData.isEmpty())
    }

    @Test
    fun testLocalisationIconResolvableIndex_Vic3OnlySprite() {
        val spritesFile = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/sprites/00_sprites.txt")
        val jobsFile = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/jobs/00_jobs.txt")
        val resourcesFile = configureMarkedFile(ParadoxGameType.Vic3, "features/index/common/merchant_wolf/resources/00_resources.txt")

        val index = FileBasedIndex.getInstance()
        val spriteInfos = index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, spritesFile.virtualFile, project)[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(setOf("GFX_wheat_bag", "GFX_text_coin"), spriteInfos.map { it.name }.toSet())

        Assert.assertTrue(index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, jobsFile.virtualFile, project).isEmpty())
        Assert.assertTrue(index.getFileData(ChronicleIndexKeys.DefinitionForLocalisationIconResolvable, resourcesFile.virtualFile, project).isEmpty())
    }

    // endregion

    private fun configureMarkedFile(
        gameType: ParadoxGameType,
        @TestDataFile testDataPath: String,
        path: String = testDataPath.removePrefix("features/index/"),
    ) = run {
        markFileInfo(gameType, path)
        myFixture.configureByFile(testDataPath)
    }
}
