package icu.windea.pls.lang.index

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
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
 * @see ParadoxDefinitionIndex
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionIndexTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Basic Property Definition

    @Test
    fun test_BasicProperty() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: __all__ 包含 3 个定义
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(3, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "l_cluster_vessel" })
        Assert.assertTrue(allInfos.all { it.source == ParadoxDefinitionSource.Property })
        Assert.assertTrue(allInfos.all { it.gameType == gameType })

        // Assert: type key
        val typeInfos = fileData[ChronicleIndexUtil.createTypeKey("l_cluster_vessel")].orEmpty()
        Assert.assertEquals(3, typeInfos.size)

        // Assert: name keys
        val expectedNames = setOf("nanite_scout", "gray_mothership", "cluster_interceptor")
        Assert.assertEquals(expectedNames, allInfos.map { it.name }.toSet())
        allInfos.forEach { info ->
            // typeKey 与 name 一致（基础场景）
            Assert.assertEquals(info.name, info.typeKey)
            // name key 存在
            Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey(info.name)])
            Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey(info.name, "l_cluster_vessel")])
        }
    }

    @Test
    fun test_BasicProperty_ElementOffset() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 每个定义的 elementOffset 互不相同
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        val offsets = allInfos.map { it.elementOffset }.toSet()
        Assert.assertEquals(3, offsets.size)
        Assert.assertTrue(offsets.all { it >= 0 })
    }

    // endregion

    // region Type Per File

    @Test
    fun test_TypePerFile() {
        // Arrange & Act: nanite_world
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")
        val naniteFile = myFixture.file

        val naniteData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, naniteFile.virtualFile, project)

        // Assert: 文件级定义
        val naniteAll = naniteData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(1, naniteAll.size)
        val naniteInfo = naniteAll.single()
        Assert.assertEquals("nanite_world", naniteInfo.name)
        Assert.assertEquals("l_cluster_world", naniteInfo.type)
        Assert.assertEquals("nanite_world", naniteInfo.typeKey)
        Assert.assertEquals(ParadoxDefinitionSource.File, naniteInfo.source)
        Assert.assertEquals(gameType, naniteInfo.gameType)

        // Assert: name key 和 type key
        Assert.assertNotNull(naniteData[ChronicleIndexUtil.createNameKey("nanite_world")])
        Assert.assertNotNull(naniteData[ChronicleIndexUtil.createTypeKey("l_cluster_world")])
        Assert.assertNotNull(naniteData[ChronicleIndexUtil.createNameTypeKey("nanite_world", "l_cluster_world")])
    }

    @Test
    fun test_TypePerFile_MultipleFiles() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")
        configureMarkedFile("features/index/common/l_cluster/worlds/barren_plain.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val typeKey = ChronicleIndexUtil.createTypeKey("l_cluster_world")
        val allWorldInfos = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, typeKey, scope).flatten()

        // Assert
        Assert.assertEquals(2, allWorldInfos.size)
        Assert.assertEquals(setOf("nanite_world", "barren_plain"), allWorldInfos.map { it.name }.toSet())
        Assert.assertTrue(allWorldInfos.all { it.source == ParadoxDefinitionSource.File })
    }

    // endregion

    // region Name Field

    @Test
    fun test_NameField() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/species/00_species.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 2 个定义，name 来自 species_name 字段
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(2, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "l_cluster_species" })

        val expectedNames = setOf("dessanu_consanguinity", "nanite_entity")
        Assert.assertEquals(expectedNames, allInfos.map { it.name }.toSet())

        // typeKey 仍然是属性键，但 name 是 species_name 的值
        val dessanuInfo = allInfos.single { it.name == "dessanu_consanguinity" }
        Assert.assertEquals("dessanu", dessanuInfo.typeKey)
        val grayInfo = allInfos.single { it.name == "nanite_entity" }
        Assert.assertEquals("gray_entity", grayInfo.typeKey)

        // name key 应基于 species_name 的值
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("dessanu_consanguinity")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("nanite_entity")])
        // 属性键不应作为 name key
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("dessanu")])
    }

    // endregion

    // region Anonymous (name_field = "")

    @Test
    fun test_AnonymousNameField() {
        // Arrange
        configureMarkedFile("features/index/common/empty_tome/anonymous_pages/00_anonymous_pages.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 匿名定义仍出现在 __all__ 和 type key 下
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(2, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "anonymous_page" })
        Assert.assertTrue(allInfos.all { it.name.isEmpty() })

        val typeInfos = fileData[ChronicleIndexUtil.createTypeKey("anonymous_page")].orEmpty()
        Assert.assertEquals(2, typeInfos.size)

        // 匿名定义不生成 name key
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("wygol_village")])
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("dracula_castle")])
    }

    // endregion

    // region Skip Root Key

    @Test
    fun test_SkipRootKey() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/stations/00_stations.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 跳过 "stations" 键，索引其下的子属性
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(2, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "l_cluster_station" })

        val expectedNames = setOf("terminal_egress", "factory_hub")
        Assert.assertEquals(expectedNames, allInfos.map { it.name }.toSet())

        // "stations" 本身不应被索引为定义
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("stations")])
        // 子属性应被索引
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("terminal_egress")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("factory_hub")])
    }

    // endregion

    // region Type Key Filter

    @Test
    fun test_TypeKeyFilter_Inclusion() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: l_gate_drive 和 hyperdrive 匹配 ftl_drive（包含过滤）
        val ftlInfos = fileData[ChronicleIndexUtil.createTypeKey("ftl_drive")].orEmpty()
        Assert.assertEquals(2, ftlInfos.size)
        Assert.assertEquals(setOf("l_gate_drive", "hyperdrive"), ftlInfos.map { it.name }.toSet())
    }

    @Test
    fun test_TypeKeyFilter_Exclusion() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: sublight_thruster 匹配 sublight_drive（排除过滤）
        val sublightInfos = fileData[ChronicleIndexUtil.createTypeKey("sublight_drive")].orEmpty()
        Assert.assertEquals(1, sublightInfos.size)
        Assert.assertEquals("sublight_thruster", sublightInfos.single().name)
    }

    @Test
    fun test_TypeKeyFilter_AllDefinitionsPresent() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 共 3 个定义（2 ftl_drive + 1 sublight_drive）
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(3, allInfos.size)
        Assert.assertEquals(setOf("ftl_drive", "sublight_drive"), allInfos.map { it.type }.toSet())
    }

    // endregion

    // region Starts With

    @Test
    fun test_StartsWith() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 3 个 l_cluster_district 定义
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(3, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "l_cluster_district" })

        // name 应去除 "d_" 前缀
        val expectedNames = setOf("nanite_foundry", "research_ring", "habitation")
        Assert.assertEquals(expectedNames, allInfos.map { it.name }.toSet())

        // typeKey 保留完整前缀
        val expectedTypeKeys = setOf("d_nanite_foundry", "d_research_ring", "d_habitation")
        Assert.assertEquals(expectedTypeKeys, allInfos.map { it.typeKey }.toSet())

        // name key 基于去除前缀后的名称
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("nanite_foundry")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("nanite_foundry", "l_cluster_district")])
        // 完整 typeKey 不应作为 name key
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("d_nanite_foundry")])
    }

    @Test
    fun test_StartsWith_PrefixMismatch() {
        // Arrange: districts 路径但包含不以 "d_" 开头的属性键
        // 由于 starts_with 要求 typeKey 匹配该前缀，不匹配前缀的属性不应被索引
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 所有 typeKey 都以 "d_" 开头
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertTrue(allInfos.all { it.typeKey.startsWith("d_") })
    }

    // endregion

    // region Type Key Regex

    @Test
    fun test_TypeKeyRegex() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/fleets/00_fleets.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 仅匹配 ^fleet_.* 正则的属性被索引为 fleet_template
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(2, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "fleet_template" })
        Assert.assertEquals(setOf("fleet_tempest", "fleet_patrol"), allInfos.map { it.name }.toSet())

        // solo_scout 不匹配正则，不应被索引
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("solo_scout")])
    }

    // endregion

    // region Skip Root Key Alternatives

    @Test
    fun test_SkipRootKey_Alternatives() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/garrisons/00_garrisons.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 跳过 ground_forces 和 naval_forces 两个根键，索引其下所有子定义
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(3, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "l_cluster_garrison" })

        val expectedNames = setOf("drone_swarm", "elite_construct", "egress_battery")
        Assert.assertEquals(expectedNames, allInfos.map { it.name }.toSet())

        // 根键本身不应被索引
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("ground_forces")])
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("naval_forces")])
    }

    // endregion

    // region Name Field Dash (name from property value)

    @Test
    fun test_NameFieldDash() {
        // Arrange
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 名称取自属性值（而非属性键）
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(3, allInfos.size)
        Assert.assertTrue(allInfos.all { it.type == "l_cluster_anomaly" })

        val expectedNames = setOf("nanite_signal", "abandoned_gateway", "empty_plain")
        Assert.assertEquals(expectedNames, allInfos.map { it.name }.toSet())

        // typeKey 仍是属性键
        val expectedTypeKeys = setOf("anomaly_1", "anomaly_2", "anomaly_3")
        Assert.assertEquals(expectedTypeKeys, allInfos.map { it.typeKey }.toSet())

        // name key 基于属性值
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("nanite_signal")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("abandoned_gateway", "l_cluster_anomaly")])
        // 属性键不应作为 name key
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("anomaly_1")])
    }

    // endregion

    // region Cross-File Aggregation

    @Test
    fun test_CrossFileAggregation_ByType() {
        // Arrange: 多个文件的同类型定义
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")
        configureMarkedFile("features/index/common/l_cluster/worlds/barren_plain.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val allKey = ChronicleIndexUtil.createAllKey()
        val allInfos = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, allKey, scope).flatten()

        // Assert: 跨文件聚合
        val worldInfos = allInfos.filter { it.type == "l_cluster_world" }
        Assert.assertEquals(2, worldInfos.size)
        Assert.assertEquals(setOf("nanite_world", "barren_plain"), worldInfos.map { it.name }.toSet())
    }

    @Test
    fun test_CrossFileAggregation_ByName() {
        // Arrange: 跨文件按 name key 聚合
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val nameKey = ChronicleIndexUtil.createNameKey("nanite_scout")
        val infos = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, nameKey, scope).flatten()

        // Assert: 仅有 l_cluster_vessel 类型的 nanite_scout
        Assert.assertEquals(1, infos.size)
        Assert.assertEquals("nanite_scout", infos.single().name)
        Assert.assertEquals("l_cluster_vessel", infos.single().type)
    }

    @Test
    fun test_CrossFileAggregation_MultipleTypes() {
        // Arrange: 加载不同类型的多个文件
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/districts/00_districts.txt")
        configureMarkedFile("features/index/common/l_cluster/anomalies/00_anomalies.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val allKey = ChronicleIndexUtil.createAllKey()
        val allInfos = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, allKey, scope).flatten()

        // Assert: 3 l_cluster_vessel + 3 l_cluster_district + 3 l_cluster_anomaly = 9
        Assert.assertEquals(9, allInfos.size)
        Assert.assertEquals(setOf("l_cluster_vessel", "l_cluster_district", "l_cluster_anomaly"), allInfos.map { it.type }.toSet())
    }

    // endregion

    // region Edge Cases

    @Test
    fun test_EmptyFile() {
        // Arrange: 文件仅含注释，无任何属性
        configureMarkedFile("features/index/common/empty_tome/glyphs/03_blank_page.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 无索引数据
        Assert.assertTrue("fileData=$fileData", fileData.isEmpty())
    }

    @Test
    fun test_NoMatchedType() {
        // Arrange: 路径无匹配的类型规则
        configureMarkedFile("features/index/common/empty_tome/unindexed_pages/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 无索引数据
        Assert.assertTrue("fileData=$fileData", fileData.isEmpty())
    }

    @Test
    fun test_TypePerFile_ElementOffset() {
        // Arrange: 文件级定义的 elementOffset 应为 0
        configureMarkedFile("features/index/common/l_cluster/worlds/nanite_world.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert
        val info = fileData[ChronicleIndexUtil.createAllKey()].orEmpty().single()
        Assert.assertEquals(ParadoxDefinitionSource.File, info.source)
        Assert.assertEquals(0, info.elementOffset)
    }

    @Test
    fun test_NameTypeKey_CrossTypeIsolation() {
        // Arrange: 加载不同类型的文件，验证 nameTypeKey 的类型隔离性
        configureMarkedFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        configureMarkedFile("features/index/common/l_cluster/drives/00_drives.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)

        // Assert: nameTypeKey 正确隔离不同类型
        val scoutVessel = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, ChronicleIndexUtil.createNameTypeKey("nanite_scout", "l_cluster_vessel"), scope).flatten()
        Assert.assertEquals(1, scoutVessel.size)

        // nanite_scout 不属于 ftl_drive 类型
        val scoutFtl = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, ChronicleIndexUtil.createNameTypeKey("nanite_scout", "ftl_drive"), scope).flatten()
        Assert.assertTrue(scoutFtl.isEmpty())

        // l_gate_drive 属于 ftl_drive 但不属于 l_cluster_vessel
        val gateVessel = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.Definition, ChronicleIndexUtil.createNameTypeKey("l_gate_drive", "l_cluster_vessel"), scope).flatten()
        Assert.assertTrue(gateVessel.isEmpty())
    }

    // endregion

    // region From Injection (create_mode)

    @Test
    fun test_DefinitionInjection_ReplaceOrCreate() {
        // Arrange: REPLACE_OR_CREATE 模式的定义注入应被索引为定义
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: 应有 1 个来自 REPLACE_OR_CREATE 的定义
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        val injectionInfos = allInfos.filter { it.source == ParadoxDefinitionSource.Injection }
        Assert.assertEquals(1, injectionInfos.size)

        val injectionInfo = injectionInfos.single()
        Assert.assertEquals("dessanu_courier", injectionInfo.name)
        Assert.assertEquals("l_cluster_vessel", injectionInfo.type)
        Assert.assertEquals("dessanu_courier", injectionInfo.typeKey)
        Assert.assertEquals(ParadoxDefinitionSource.Injection, injectionInfo.source)
        Assert.assertEquals(gameType, injectionInfo.gameType)

        // Assert: name key 和 type key 存在
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameKey("dessanu_courier")])
        Assert.assertNotNull(fileData[ChronicleIndexUtil.createNameTypeKey("dessanu_courier", "l_cluster_vessel")])
    }

    @Test
    fun test_DefinitionInjection_NonDefinitionModes_NotIndexed() {
        // Arrange: INJECT/REPLACE/TRY_INJECT 等非 create_mode 不应被索引为定义
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Definition, psiFile.virtualFile, project)

        // Assert: INJECT:nanite_scout 不应被索引
        val scoutInfos = fileData[ChronicleIndexUtil.createNameKey("nanite_scout")].orEmpty()
        Assert.assertTrue("INJECT mode should not be indexed as definition", scoutInfos.isEmpty())

        // Assert: REPLACE:gray_mothership 不应被索引
        val mothershipInfos = fileData[ChronicleIndexUtil.createNameKey("gray_mothership")].orEmpty()
        Assert.assertTrue("REPLACE mode should not be indexed as definition", mothershipInfos.isEmpty())

        // Assert: TRY_INJECT:shared_name 不应被索引
        val sharedNameInfos = fileData[ChronicleIndexUtil.createNameKey("shared_name")].orEmpty()
        Assert.assertTrue("TRY_INJECT mode should not be indexed as definition", sharedNameInfos.isEmpty())
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): String {
        markFileInfo(gameType, path)
        myFixture.configureByFile(testDataPath)
        return path
    }
}
