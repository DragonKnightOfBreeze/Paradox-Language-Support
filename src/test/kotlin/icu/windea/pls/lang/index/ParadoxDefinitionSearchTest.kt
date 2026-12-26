package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxDefinitionSource
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionSearchTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Search All

    @Test
    fun test_All() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: l_cluster_vessel(3) + ftl_drive(2) + sublight_drive(1) = 6
        Assert.assertEquals(6, results.size)
        Assert.assertTrue(results.any { it.name == "nanite_scout" && it.type == "l_cluster_vessel" })
        Assert.assertTrue(results.any { it.name == "gray_mothership" && it.type == "l_cluster_vessel" })
        Assert.assertTrue(results.any { it.name == "cluster_interceptor" && it.type == "l_cluster_vessel" })
        Assert.assertTrue(results.any { it.name == "l_gate_drive" && it.type == "ftl_drive" })
        Assert.assertTrue(results.any { it.name == "hyperdrive" && it.type == "ftl_drive" })
        Assert.assertTrue(results.any { it.name == "sublight_thruster" && it.type == "sublight_drive" })
    }

    // endregion

    // region Search By Name

    @Test
    fun test_ByName() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("nanite_scout", null, selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("nanite_scout", result.name)
        Assert.assertEquals("l_cluster_vessel", result.type)
        Assert.assertEquals(ParadoxDefinitionSource.Property, result.source)
    }

    @Test
    fun test_ByName_NotFound() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("nonexistent_vessel", null, selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region Search By Type

    @Test
    fun test_ByType() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "l_cluster_vessel", selector).findAll()

        // Assert
        Assert.assertEquals(3, results.size)
        Assert.assertTrue(results.all { it.type == "l_cluster_vessel" })
        Assert.assertEquals(setOf("nanite_scout", "gray_mothership", "cluster_interceptor"), results.map { it.name }.toSet())
    }

    @Test
    fun test_ByType_FtlDrive() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "ftl_drive", selector).findAll()

        // Assert: 仅 l_gate_drive 和 hyperdrive 匹配 ftl_drive
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("l_gate_drive", "hyperdrive"), results.map { it.name }.toSet())
    }

    // endregion

    // region Search By Name And Type

    @Test
    fun test_ByNameAndType() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("gray_mothership", "l_cluster_vessel", selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("gray_mothership", result.name)
        Assert.assertEquals("l_cluster_vessel", result.type)
    }

    @Test
    fun test_ByNameAndType_Mismatch() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act: 名字存在但类型不匹配
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("nanite_scout", "ftl_drive", selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region Search Element

    @Test
    fun test_SearchElement() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionSearch.searchElement("nanite_scout", "l_cluster_vessel", selector).findAll()

        // Assert
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("nanite_scout", elements.single().name)
    }

    @Test
    fun test_SearchElement_TypePerFile() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionSearch.searchElement("nanite_world", "l_cluster_world", selector).findAll()

        // Assert
        Assert.assertEquals(1, elements.size)
        // 文件级定义的元素应为 ParadoxScriptFile
        Assert.assertTrue(elements.single() is icu.windea.pls.script.psi.ParadoxScriptFile)
    }

    @Test
    fun test_SearchElement_NameField() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/species/00_species.txt")

        // Act: 用 name_field 的值搜索
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionSearch.searchElement("dessanu_consanguinity", "l_cluster_species", selector).findAll()

        // Assert
        Assert.assertEquals(1, elements.size)
        // 对应的 PSI 属性键是 "dessanu"
        Assert.assertEquals("dessanu", elements.single().name)
    }

    // endregion

    // region Search with File Scope

    @Test
    fun test_WithFileScope() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        val vesselsFile = myFixture.file.virtualFile
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")

        // Act: 仅搜索 vessels 文件
        val fileScope = GlobalSearchScope.fileScope(project, vesselsFile)
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(fileScope)
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: 仅包含 l_cluster_vessel 定义
        Assert.assertEquals(3, results.size)
        Assert.assertTrue(results.all { it.type == "l_cluster_vessel" })
    }

    // endregion

    // region Search Skip Root Key

    @Test
    fun test_SkipRootKey() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/stations/00_stations.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "l_cluster_station", selector).findAll()

        // Assert: 跳过 "stations" 顶级键，索引其下的子定义
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("terminal_egress", "factory_hub"), results.map { it.name }.toSet())
    }

    // endregion

    // region Search Anonymous

    @Test
    fun test_Anonymous() {
        // Arrange
        configureMarkedFile("features/index/common/empty_tome/anonymous_pages/00_anonymous_pages.txt")

        // Act: 按类型搜索匿名定义
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "anonymous_page", selector).findAll()

        // Assert: 匿名定义也能通过类型查找
        Assert.assertEquals(2, results.size)
        Assert.assertTrue(results.all { it.name.isEmpty() })
        Assert.assertTrue(results.all { it.type == "anonymous_page" })
    }

    @Test
    fun test_Anonymous_ByNameReturnsNothing() {
        // Arrange
        configureMarkedFile("features/index/common/empty_tome/anonymous_pages/00_anonymous_pages.txt")

        // Act: 用属性键名搜索不应返回匿名定义
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("wygol_village", "anonymous_page", selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region Search Starts With

    @Test
    fun test_StartsWith() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")

        // Act: 用去除前缀后的名称搜索
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("nanite_foundry", "l_cluster_district", selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("nanite_foundry", result.name)
        Assert.assertEquals("l_cluster_district", result.type)
        Assert.assertEquals("d_nanite_foundry", result.typeKey)
    }

    @Test
    fun test_StartsWith_AllByType() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "l_cluster_district", selector).findAll()

        // Assert
        Assert.assertEquals(3, results.size)
        Assert.assertEquals(setOf("nanite_foundry", "research_ring", "habitation"), results.map { it.name }.toSet())
    }

    // endregion

    // region Search Type Key Regex

    @Test
    fun test_TypeKeyRegex() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/fleets/00_fleets.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "fleet_template", selector).findAll()

        // Assert: 仅匹配正则的定义
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("fleet_tempest", "fleet_patrol"), results.map { it.name }.toSet())
    }

    @Test
    fun test_TypeKeyRegex_ByName() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/fleets/00_fleets.txt")

        // Act: 不匹配正则的属性名搜索不到结果
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("solo_scout", "fleet_template", selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region Search Skip Root Key Alternatives

    @Test
    fun test_SkipRootKey_Alternatives() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/garrisons/00_garrisons.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "l_cluster_garrison", selector).findAll()

        // Assert: 跨两种根键，所有子定义均可搜到
        Assert.assertEquals(3, results.size)
        Assert.assertEquals(setOf("drone_swarm", "elite_construct", "egress_battery"), results.map { it.name }.toSet())
    }

    // endregion

    // region Search Name Field Dash

    @Test
    fun test_NameFieldDash() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")

        // Act: 用属性值（name_field = "-"）搜索
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("nanite_signal", "l_cluster_anomaly", selector).findFirst()

        // Assert
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("nanite_signal", result.name)
        Assert.assertEquals("anomaly_1", result.typeKey)
    }

    @Test
    fun test_NameFieldDash_TypeKeyNotSearchable() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")

        // Act: 用属性键搜索应返回空（因为 name 取自属性值）
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("anomaly_1", "l_cluster_anomaly", selector).findFirst()

        // Assert
        Assert.assertNull(result)
    }

    // endregion

    // region searchFile / searchProperty

    @Test
    fun test_SearchFile_TypePerFile() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val files = ParadoxDefinitionSearch.searchFile("nanite_world", "l_cluster_world", selector).findAll()

        // Assert: 文件级定义通过 searchFile 可获取 PsiFile
        Assert.assertEquals(1, files.size)
        Assert.assertTrue(files.single() is icu.windea.pls.script.psi.ParadoxScriptFile)
    }

    @Test
    fun test_SearchFile_PropertyDefinition() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act: 属性级定义通过 searchFile 应返回空
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val files = ParadoxDefinitionSearch.searchFile("nanite_scout", "l_cluster_vessel", selector).findAll()

        // Assert
        Assert.assertTrue(files.isEmpty())
    }

    @Test
    fun test_SearchProperty() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val properties = ParadoxDefinitionSearch.searchProperty("nanite_scout", "l_cluster_vessel", selector).findAll()

        // Assert: 属性级定义通过 searchProperty 可获取 ParadoxScriptProperty
        Assert.assertEquals(1, properties.size)
        Assert.assertEquals("nanite_scout", properties.single().name)
    }

    @Test
    fun test_SearchProperty_FileDefinition() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")

        // Act: 文件级定义通过 searchProperty 应返回空
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val properties = ParadoxDefinitionSearch.searchProperty("nanite_world", "l_cluster_world", selector).findAll()

        // Assert
        Assert.assertTrue(properties.isEmpty())
    }

    // endregion

    // region Comprehensive Cross-Type Search

    @Test
    fun test_Comprehensive_AllTypes() {
        // Arrange: 加载所有类型的测试文件
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")
        configureMarkedFile("features/index/common/l_cluster/worlds/barren_plain.txt")
        configureMarkedFile("features/index/common/l_cluster/species/00_species.txt")
        configureMarkedFile("features/index/common/empty_tome/anonymous_pages/00_anonymous_pages.txt")
        configureMarkedFile("features/index/common/l_cluster/stations/00_stations.txt")
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")
        configureMarkedFile("features/index/common/l_cluster/fleets/00_fleets.txt")
        configureMarkedFile("features/index/common/l_cluster/garrisons/00_garrisons.txt")
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: 各类型定义总数
        // l_cluster_vessel(3) + l_cluster_world(2) + l_cluster_species(2) + anonymous_page(2)
        // + l_cluster_station(2) + ftl_drive(2) + sublight_drive(1)
        // + l_cluster_district(3) + fleet_template(2) + l_cluster_garrison(3) + l_cluster_anomaly(3)
        Assert.assertEquals(25, results.size)

        // 验证每种类型的数量
        val byType = results.groupBy { it.type }
        Assert.assertEquals(3, byType["l_cluster_vessel"]?.size)
        Assert.assertEquals(2, byType["l_cluster_world"]?.size)
        Assert.assertEquals(2, byType["l_cluster_species"]?.size)
        Assert.assertEquals(2, byType["anonymous_page"]?.size)
        Assert.assertEquals(2, byType["l_cluster_station"]?.size)
        Assert.assertEquals(2, byType["ftl_drive"]?.size)
        Assert.assertEquals(1, byType["sublight_drive"]?.size)
        Assert.assertEquals(3, byType["l_cluster_district"]?.size)
        Assert.assertEquals(2, byType["fleet_template"]?.size)
        Assert.assertEquals(3, byType["l_cluster_garrison"]?.size)
        Assert.assertEquals(3, byType["l_cluster_anomaly"]?.size)
    }

    @Test
    fun test_Comprehensive_MixedSourceTypes() {
        // Arrange: 加载文件级和属性级定义
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: 混合 source 类型
        Assert.assertEquals(4, results.size)
        val fileSources = results.filter { it.source == ParadoxDefinitionSource.File }
        val propertySources = results.filter { it.source == ParadoxDefinitionSource.Property }
        Assert.assertEquals(1, fileSources.size)
        Assert.assertEquals("l_cluster_world", fileSources.single().type)
        Assert.assertEquals(3, propertySources.size)
        Assert.assertTrue(propertySources.all { it.type == "l_cluster_vessel" })
    }

    @Test
    fun test_Comprehensive_MultiFileScope() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        val vesselsFile = myFixture.file.virtualFile
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")
        val districtsFile = myFixture.file.virtualFile
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")

        // Act: 仅搜索 vessels + districts 两个文件
        val unionScope = GlobalSearchScope.filesScope(project, listOf(vesselsFile, districtsFile))
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(unionScope)
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: 3 l_cluster_vessel + 3 l_cluster_district = 6（排除 l_cluster_anomaly）
        Assert.assertEquals(6, results.size)
        Assert.assertEquals(setOf("l_cluster_vessel", "l_cluster_district"), results.map { it.type }.toSet())
    }

    // endregion

    // region Edge Cases

    @Test
    fun test_EmptyFile() {
        // Arrange: 文件仅含注释
        configureMarkedFile("features/index/common/empty_tome/glyphs/03_blank_page.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert
        Assert.assertTrue(results.isEmpty())
    }

    @Test
    fun test_SearchElement_StartsWith() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")

        // Act: 用去前缀的 name 搜索 element
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionSearch.searchElement("nanite_foundry", "l_cluster_district", selector).findAll()

        // Assert: PSI 元素的属性键保留完整前缀
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("d_nanite_foundry", elements.single().name)
    }

    @Test
    fun test_SearchElement_NameFieldDash() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")

        // Act: 用属性值（name_field="-"的 name）搜索 element
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elements = ParadoxDefinitionSearch.searchElement("nanite_signal", "l_cluster_anomaly", selector).findAll()

        // Assert: PSI 元素的属性键是 typeKey（anomaly_1），而非 name
        Assert.assertEquals(1, elements.size)
        Assert.assertEquals("anomaly_1", elements.single().name)
    }

    @Test
    fun test_ByNameOnly_AcrossMultipleTypes() {
        // Arrange: 加载多种类型的文件
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")

        // Act: 仅按名称搜索，不指定类型
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val result = ParadoxDefinitionSearch.search("l_gate_drive", null, selector).findFirst()

        // Assert: 能找到且类型正确
        Assert.assertNotNull(result)
        result!!
        Assert.assertEquals("l_gate_drive", result.name)
        Assert.assertEquals("ftl_drive", result.type)
    }

    // endregion

    // region From Injection (create_mode)

    @Test
    fun test_DefinitionInjection_ReplaceOrCreate() {
        // Arrange: REPLACE_OR_CREATE 模式的定义注入应被索引为定义
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: 应有 1 个来自 REPLACE_OR_CREATE 的定义
        val injectionInfos = results.filter { it.source == ParadoxDefinitionSource.Injection }
        Assert.assertEquals(1, injectionInfos.size)

        val injectionInfo = injectionInfos.single()
        Assert.assertEquals("dessanu_courier", injectionInfo.name)
        Assert.assertEquals("l_cluster_vessel", injectionInfo.type)
        Assert.assertEquals("dessanu_courier", injectionInfo.typeKey)
        Assert.assertEquals(ParadoxDefinitionSource.Injection, injectionInfo.source)
        Assert.assertEquals(gameType, injectionInfo.gameType)
    }

    @Test
    fun test_DefinitionInjection_NonDefinitionModes_NotIndexed() {
        // Arrange: INJECT/REPLACE/TRY_INJECT 等非 create_mode 不应被索引为定义
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")

        // Act
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, null, selector).findAll()

        // Assert: INJECT:nanite_scout 不应被索引
        val scoutInfos = results.filter { it.name == "nanite_scout" }
        Assert.assertTrue("INJECT mode should not be indexed as definition", scoutInfos.isEmpty())

        // Assert: REPLACE:gray_mothership 不应被索引
        val mothershipInfos = results.filter { it.name == "gray_mothership" }
        Assert.assertTrue("REPLACE mode should not be indexed as definition", mothershipInfos.isEmpty())

        // Assert: TRY_INJECT:shared_name 不应被索引
        val sharedNameInfos = results.filter { it.name == "shared_name" }
        Assert.assertTrue("TRY_INJECT mode should not be indexed as definition", sharedNameInfos.isEmpty())
    }

    // endregion

    // region Search By Subtypes (inherited subtypes)

    @Test
    fun test_BySubtypes_Basic() {
        // Arrange: 加载事件测试数据
        configureMarkedFile("features/index/events/00_events.txt")

        // Act: 按 country 子类型搜索（使用类型表达式格式 "type.subtype"）
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "event.country", selector).findAll()

        // Assert: parent_event 和 child_event 都是 country_event
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("l_cluster.parent_event", "l_cluster.child_event"), results.map { it.name }.toSet())
    }

    @Test
    fun test_BySubtypes_InheritedFromParent() {
        // Arrange: 加载事件测试数据
        configureMarkedFile("features/index/events/00_events.txt")

        // Act: 按 triggered 子类型搜索（使用类型表达式格式 "type.subtype"）
        // parent_event 有 is_triggered_only = yes，所以有 triggered 子类型
        // child_event 继承自 parent_event，应该继承 triggered 子类型
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "event.triggered", selector).findAll()

        // Assert: parent_event 和 child_event 都应该有 triggered 子类型
        // child_event 的 triggered 子类型是从 parent_event 继承的
        Assert.assertTrue("parent_event should have triggered subtype", results.any { it.name == "l_cluster.parent_event" })
        Assert.assertTrue("child_event should inherit triggered subtype from parent_event", results.any { it.name == "l_cluster.child_event" })
    }

    @Test
    fun test_BySubtypes_NotInherited() {
        // Arrange: 加载事件测试数据
        configureMarkedFile("features/index/events/00_events.txt")

        // Act: simple_event 没有 triggered 子类型
        // child_simple_event 继承自 simple_event，也不应该有 triggered 子类型
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "event.triggered", selector).findAll()

        // Assert: simple_event 和 child_simple_event 都不应该在结果中
        Assert.assertFalse("simple_event should not have triggered subtype", results.any { it.name == "l_cluster.simple_event" })
        Assert.assertFalse("child_simple_event should not have triggered subtype", results.any { it.name == "l_cluster.child_simple_event" })
    }

    @Test
    fun test_BySubtypes_MultipleSubtypes() {
        // Arrange: 加载事件测试数据
        configureMarkedFile("features/index/events/00_events.txt")

        // Act: 按 country + triggered 两个子类型搜索（使用类型表达式格式 "type.subtype1.subtype2"）
        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val results = ParadoxDefinitionSearch.search(null, "event.country.triggered", selector).findAll()

        // Assert: 只有 parent_event 和 child_event 同时满足两个条件
        Assert.assertEquals(2, results.size)
        Assert.assertEquals(setOf("l_cluster.parent_event", "l_cluster.child_event"), results.map { it.name }.toSet())
    }

    // endregion

    // region Grimoires

    @Test
    fun test_Grimoires_DualSubtype() {
        configureMarkedFile("features/index/common/grimoires/00_grimoires.txt")

        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val elementalBooks = ParadoxDefinitionSearch.search(null, "grimoire.elemental_art", selector).findAll().map { it.name }.toSet()
        val spiritBooks = ParadoxDefinitionSearch.search(null, "grimoire.spirit_art", selector).findAll().map { it.name }.toSet()
        val dualBooks = ParadoxDefinitionSearch.search(null, "grimoire.elemental_art.spirit_art", selector).findAll().map { it.name }.toSet()

        Assert.assertEquals(setOf("book_of_breeze", "book_of_explosion", "the_changing_earth"), elementalBooks)
        Assert.assertEquals(setOf("the_changing_earth", "book_of_ripples", "book_of_the_curtain", "fantasy_guide_book"), spiritBooks)
        Assert.assertEquals(setOf("the_changing_earth"), dualBooks)
    }

    @Test
    fun test_GrimoireWeapons_Basic() {
        configureMarkedFile("features/index/common/grimoires/weapons/00_grimoire_weapons.txt")

        val selector = ParadoxDefinitionSearch.selector(project, myFixture.file).withSearchScope(GlobalSearchScope.projectScope(project))
        val levitating = ParadoxDefinitionSearch.search(null, "grimoire_weapon.levitating", selector).findAll().map { it.name }.toSet()
        val swords = ParadoxDefinitionSearch.search(null, "grimoire_weapon.sword", selector).findAll().map { it.name }.toSet()
        val greatswords = ParadoxDefinitionSearch.search(null, "grimoire_weapon.greatsword", selector).findAll().map { it.name }.toSet()

        Assert.assertEquals(setOf("sylphs_blessing", "lunar_blade"), levitating)
        Assert.assertEquals(setOf("sylphs_blessing"), swords)
        Assert.assertEquals(setOf("lunar_blade"), greatswords)
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
