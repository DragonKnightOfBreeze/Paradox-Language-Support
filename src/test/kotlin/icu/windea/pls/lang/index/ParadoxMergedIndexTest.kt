package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.startOffset
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.index.ParadoxDynamicValueIndexInfo
import icu.windea.pls.model.index.ParadoxEventInEventIndexInfo
import icu.windea.pls.model.index.ParadoxEventInOnActionIndexInfo
import icu.windea.pls.model.index.ParadoxIndexInfo
import icu.windea.pls.model.index.ParadoxLocalisationParameterIndexInfo
import icu.windea.pls.model.index.ParadoxMeshLocatorIndexInfo
import icu.windea.pls.model.index.ParadoxOnActionInEventIndexInfo
import icu.windea.pls.model.index.ParadoxParameterIndexInfo
import icu.windea.pls.model.index.ParadoxScopeInferrableDefinitionIndexInfo
import icu.windea.pls.model.index.ParadoxShaderEffectIndexInfo
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [ParadoxMergedIndex] 查询结果与契约的直接测试。
 *
 * 仅断言构建完成后的索引查询结果与字段契约，不耦合内部构建实现细节。
 *
 * @see ParadoxMergedIndex
 * @see ParadoxMergedIndexTypes
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxMergedIndexTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region DynamicValue

    @Test
    fun testDynamicValue_ReadWriteAccessAndDistinct() {
        val file = configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxDynamicValueIndexInfo>(file, ParadoxMergedIndexTypes.DynamicValue)

        val expected = listOf(
            ParadoxDynamicValueIndexInfo("wheat_stock", "merchant_ledger_tag", ReadWriteAccess.Read, gameType),
            ParadoxDynamicValueIndexInfo("wheat_stock", "merchant_ledger_tag", ReadWriteAccess.Write, gameType),
            ParadoxDynamicValueIndexInfo("amber_stock", "merchant_ledger_tag", ReadWriteAccess.Read, gameType),
            ParadoxDynamicValueIndexInfo("amber_stock", "merchant_ledger_tag", ReadWriteAccess.Write, gameType),
            ParadoxDynamicValueIndexInfo("caravan_route", "merchant_shared_tag", ReadWriteAccess.Read, gameType),
            ParadoxDynamicValueIndexInfo("caravan_route", "merchant_shared_tag", ReadWriteAccess.Write, gameType),
            ParadoxDynamicValueIndexInfo("coin_mint", "merchant_shared_tag", ReadWriteAccess.Write, gameType),
        )
        // 同一文件内重复的 Read(caravan_route) 应去重，但 Read 与 Write 各自保留
        Assert.assertEquals(expected.size, infos.size)
        Assert.assertEquals(expected.toSet(), infos.toSet())
    }

    @Test
    fun testDynamicValue_CrossFileAggregation() {
        configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        configureMarkedFile("features/index/common/merged_samples/01_merged_samples_extra.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val collected = mutableListOf<ParadoxDynamicValueIndexInfo>()
        ChronicleIndexService.processAllFileDataWithKey(ParadoxMergedIndexTypes.DynamicValue, project, scope, gameType) { _, infos ->
            collected += infos
            true
        }

        val wheatReads = collected.filter { it.name == "wheat_stock" && it.type == "merchant_ledger_tag" && it.readWriteAccess == ReadWriteAccess.Read }
        Assert.assertEquals(2, wheatReads.size)

        val martenWrites = collected.filter { it.name == "marten_stock" && it.type == "merchant_ledger_tag" && it.readWriteAccess == ReadWriteAccess.Write }
        Assert.assertEquals(1, martenWrites.size)

        val caravanWrites = collected.filter { it.name == "caravan_route" && it.type == "merchant_shared_tag" && it.readWriteAccess == ReadWriteAccess.Write }
        Assert.assertEquals(2, caravanWrites.size)
    }

    @Test
    fun testDynamicValue_FromCsvColumn() {
        val file = configureMarkedFile("features/index/common/grimoires/indexes/00_grimoire_indexes.csv")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxDynamicValueIndexInfo>(file, ParadoxMergedIndexTypes.DynamicValue)
        Assert.assertTrue(infos.isNotEmpty())
        Assert.assertTrue(infos.all { it.type == "grimoire_index_tag" && it.gameType == gameType })
        Assert.assertTrue(infos.any { it.name == "protection" })
        Assert.assertTrue(infos.any { it.name == "traversal" })
    }

    // endregion

    // region Parameter & ParameterWithReadAccess

    @Test
    fun testParameter_WriteArgumentsInEventCall() {
        val file = configureMarkedFile("features/index/events/01_l_cluster_links.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxParameterIndexInfo>(file, ParadoxMergedIndexTypes.Parameter)
        val expected = setOf(
            ParadoxParameterIndexInfo("TARGET_TOOLTIP", "scripted_effect@l_cluster_apply_nanites", ReadWriteAccess.Write, gameType),
            ParadoxParameterIndexInfo("REQUIRED_FLAG", "scripted_effect@l_cluster_apply_nanites", ReadWriteAccess.Write, gameType),
            ParadoxParameterIndexInfo("OPTIONAL_AMOUNT", "scripted_effect@l_cluster_apply_nanites", ReadWriteAccess.Write, gameType),
        )
        Assert.assertEquals(expected, infos.toSet())
    }

    @Test
    fun testParameterWithReadAccess_InScriptedEffect() {
        val file = configureMarkedFile("features/index/common/scripted_effects/00_l_cluster_effects.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxParameterIndexInfo>(file, ParadoxMergedIndexTypes.ParameterWithReadAccess)
        val expected = setOf(
            ParadoxParameterIndexInfo("TARGET_TOOLTIP", "scripted_effect@l_cluster_apply_nanites", ReadWriteAccess.Read, gameType),
            ParadoxParameterIndexInfo("REQUIRED_FLAG", "scripted_effect@l_cluster_apply_nanites", ReadWriteAccess.Read, gameType),
            ParadoxParameterIndexInfo("OPTIONAL_AMOUNT", "scripted_effect@l_cluster_apply_nanites", ReadWriteAccess.Read, gameType),
        )
        Assert.assertEquals(expected, infos.toSet())
    }

    // endregion

    // region LocalisationParameter

    @Test
    fun testLocalisationParameter() {
        val file = configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxLocalisationParameterIndexInfo>(file, ParadoxMergedIndexTypes.LocalisationParameter)
        Assert.assertEquals(
            listOf(ParadoxLocalisationParameterIndexInfo("LEDGER_PARAM", "LEDGER_TITLE", gameType)),
            infos,
        )
    }

    // endregion

    // region ScopeInferrableDefinition

    @Test
    fun testScopeInferrableDefinition() {
        configureMarkedFile("features/index/common/scripted_effects/00_l_cluster_effects.txt")
        val file = configureMarkedFile("features/index/events/01_l_cluster_links.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxScopeInferrableDefinitionIndexInfo>(file, ParadoxMergedIndexTypes.ScopeInferrableDefinition)
        val callInfo = infos.singleOrNull { it.definitionName == "l_cluster_apply_nanites" }
        Assert.assertNotNull("Expected l_cluster_apply_nanites in $infos", callInfo)
        callInfo!!
        Assert.assertEquals("scripted_effect", callInfo.typeExpression)
        Assert.assertEquals(gameType, callInfo.gameType)
        Assert.assertTrue(callInfo.definitionElementOffset >= 0)
    }

    // endregion

    // region EventInOnAction / EventInEvent / OnActionInEvent

    @Test
    fun testEventInOnAction() {
        val file = configureMarkedFile("features/index/common/on_actions/00_l_cluster_on_actions.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxEventInOnActionIndexInfo>(file, ParadoxMergedIndexTypes.EventInOnAction)
        Assert.assertEquals(
            setOf("l_cluster.1", "l_cluster.2", "l_cluster.3"),
            infos.map { it.eventName }.toSet(),
        )
        Assert.assertTrue(infos.all { it.containingOnActionName == "on_l_cluster_pulse" && it.gameType == gameType })
    }

    @Test
    fun testEventInEvent_WithAndWithoutScopesOffset() {
        val file = configureMarkedFile("features/index/events/01_l_cluster_links.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxEventInEventIndexInfo>(file, ParadoxMergedIndexTypes.EventInEvent)
        val event2Info = infos.single { it.eventName == "l_cluster.2" }
        val event3Info = infos.single { it.eventName == "l_cluster.3" }

        val properties = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java)
        val expectedScopesOffset = properties
            .single { prop -> prop.name == "country_event" && prop.block?.propertyList?.any { it.name == "id" && it.value == "l_cluster.2" } == true && prop.block?.propertyList?.any { it.name == "scopes" } == true }
            .let { prop -> prop.block!!.propertyList.single { it.name == "scopes" }.startOffset }

        Assert.assertEquals("l_cluster.1", event2Info.containingEventName)
        Assert.assertEquals("country", event2Info.containingEventScope)
        Assert.assertEquals(expectedScopesOffset, event2Info.scopesElementOffset)
        Assert.assertEquals(gameType, event2Info.gameType)

        Assert.assertEquals("l_cluster.1", event3Info.containingEventName)
        Assert.assertEquals("country", event3Info.containingEventScope)
        Assert.assertEquals(-1, event3Info.scopesElementOffset)
        Assert.assertEquals(gameType, event3Info.gameType)
    }

    @Test
    fun testOnActionInEvent_WithAndWithoutScopesOffset() {
        val file = configureMarkedFile("features/index/events/01_l_cluster_links.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxOnActionInEventIndexInfo>(file, ParadoxMergedIndexTypes.OnActionInEvent)
        val primaryInfo = infos.single { it.onActionName == "on_l_cluster_pulse" }
        val secondaryInfo = infos.single { it.onActionName == "on_l_cluster_secondary" }

        val properties = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java)
        val expectedScopesOffset = properties
            .single { it.name == "fire_on_action" && it.text.contains("on_l_cluster_pulse") }
            .let { prop -> PsiTreeUtil.findChildrenOfType(prop, ParadoxScriptProperty::class.java).single { it.name == "scopes" }.startOffset }

        Assert.assertEquals("l_cluster.1", primaryInfo.containingEventName)
        Assert.assertEquals("country", primaryInfo.containingEventScope)
        Assert.assertEquals(expectedScopesOffset, primaryInfo.scopesElementOffset)
        Assert.assertEquals(gameType, primaryInfo.gameType)

        Assert.assertEquals("l_cluster.1", secondaryInfo.containingEventName)
        Assert.assertEquals("country", secondaryInfo.containingEventScope)
        Assert.assertEquals(-1, secondaryInfo.scopesElementOffset)
        Assert.assertEquals(gameType, secondaryInfo.gameType)
    }

    // endregion

    // region ShaderEffect & MeshLocator

    @Test
    fun testShaderEffect() {
        val file = configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxShaderEffectIndexInfo>(file, ParadoxMergedIndexTypes.ShaderEffect)
        Assert.assertEquals(
            listOf(ParadoxShaderEffectIndexInfo("effects/paradox_test_shader", gameType)),
            infos,
        )
    }

    @Test
    fun testMeshLocator() {
        val file = configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val infos = queryMergedInfos<ParadoxMeshLocatorIndexInfo>(file, ParadoxMergedIndexTypes.MeshLocator)
        Assert.assertEquals(
            setOf(
                ParadoxMeshLocatorIndexInfo("locator_bow", gameType),
                ParadoxMeshLocatorIndexInfo("locator_stern", gameType),
            ),
            infos.toSet(),
        )
    }

    // endregion

    private inline fun <reified T : ParadoxIndexInfo> queryMergedInfos(file: PsiFile, mergedIndexType: ParadoxMergedIndexType<T>): List<T> {
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.Merged, file.virtualFile, project)
        return fileData[mergedIndexType.key].orEmpty().filterIsInstance<T>()
    }

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
