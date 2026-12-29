package icu.windea.pls.lang.index

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.startOffset
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.index.ParadoxDefinitionInjectionIndexInfo
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionInjectionIndex
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionInjectionIndexTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Vic3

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

    // region Basic Injection

    @Test
    fun test_Basic() {
        // Arrange: 基础 INJECT 模式
        configureMarkedFile("features/index/common/ai_strategies/00_default.txt")
        configureMarkedFile("features/index/common/ai_strategies/01_inject.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val allData = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.DefinitionInjection, ChronicleIndexUtil.createAllKey(), scope).flatten()

        // Assert
        val expect = listOf(
            ParadoxDefinitionInjectionIndexInfo("INJECT", "ai_strategy_default", "ai_strategy", 0, gameType)
        )
        Assert.assertEquals(expect, allData)
    }

    // endregion

    // region Multiple Modes

    @Test
    fun test_MultipleModes() {
        // Arrange: 同一文件中 INJECT / REPLACE / TRY_INJECT / REPLACE_OR_CREATE 模式
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val psiFile = myFixture.file

        val properties = PsiTreeUtil.findChildrenOfType(psiFile, ParadoxScriptProperty::class.java)
        val injectScout = properties.single { it.name == "INJECT:nanite_scout" }
        val replaceMothership = properties.single { it.name == "REPLACE:gray_mothership" }
        val newCourier = properties.single { it.name == "REPLACE_OR_CREATE:dessanu_courier" }
        val tryInjectShared = properties.single { it.name == "TRY_INJECT:shared_name" }

        val expectedInfos = listOf(
            ParadoxDefinitionInjectionIndexInfo("INJECT", "nanite_scout", "l_cluster_vessel", injectScout.startOffset, gameType),
            ParadoxDefinitionInjectionIndexInfo("REPLACE", "gray_mothership", "l_cluster_vessel", replaceMothership.startOffset, gameType),
            ParadoxDefinitionInjectionIndexInfo("REPLACE_OR_CREATE", "dessanu_courier", "l_cluster_vessel", newCourier.startOffset, gameType),
            ParadoxDefinitionInjectionIndexInfo("TRY_INJECT", "shared_name", "l_cluster_vessel", tryInjectShared.startOffset, gameType),
        )

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert: key 分发
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(4, allInfos.size)
        Assert.assertEquals(expectedInfos.toSet(), allInfos.toSet())

        val typeInfos = fileData[ChronicleIndexUtil.createTypeKey("l_cluster_vessel")].orEmpty()
        Assert.assertEquals(4, typeInfos.size)

        Assert.assertEquals(listOf(expectedInfos[0]), fileData[ChronicleIndexUtil.createNameKey("nanite_scout")])
        Assert.assertEquals(listOf(expectedInfos[0]), fileData[ChronicleIndexUtil.createNameTypeKey("nanite_scout", "l_cluster_vessel")])
    }

    @Test
    fun test_MultipleModes_IgnoredCases() {
        // Arrange: 验证非法写法被正确忽略
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert: 标量值（非块）应被忽略
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("vessel_scalar")])
        // 未知模式应被忽略
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("should_be_ignored")])
        // 参数化表达式应被忽略
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("A_\$PARAM\$_B")])
        // 嵌套属性（非顶层）应被忽略
        Assert.assertNull(fileData[ChronicleIndexUtil.createNameKey("nested_should_be_ignored")])
    }

    @Test
    fun test_AllSixModes() {
        // Arrange: 同一文件中全部 6 种定义注入模式
        configureMarkedFile("features/index/common/l_cluster/vessels/02_all_modes_inject.txt")
        val psiFile = myFixture.file

        val properties = PsiTreeUtil.findChildrenOfType(psiFile, ParadoxScriptProperty::class.java)
        val expectedInfos = listOf(
            "INJECT:nanite_scout" to ("INJECT" to "nanite_scout"),
            "REPLACE:gray_mothership" to ("REPLACE" to "gray_mothership"),
            "TRY_INJECT:shared_name" to ("TRY_INJECT" to "shared_name"),
            "TRY_REPLACE:cluster_cruiser" to ("TRY_REPLACE" to "cluster_cruiser"),
            "INJECT_OR_CREATE:dessanu_escort" to ("INJECT_OR_CREATE" to "dessanu_escort"),
            "REPLACE_OR_CREATE:dessanu_courier" to ("REPLACE_OR_CREATE" to "dessanu_courier"),
        ).map { (propName, modeTarget) ->
            val prop = properties.single { it.name == propName }
            ParadoxDefinitionInjectionIndexInfo(modeTarget.first, modeTarget.second, "l_cluster_vessel", prop.startOffset, gameType)
        }

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert: 全部 6 种模式均被索引，声明顺序保持一致
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        Assert.assertEquals(expectedInfos, allInfos)
        Assert.assertEquals(expectedInfos, fileData[ChronicleIndexUtil.createTypeKey("l_cluster_vessel")])
        Assert.assertEquals(
            setOf("INJECT", "REPLACE", "TRY_INJECT", "TRY_REPLACE", "INJECT_OR_CREATE", "REPLACE_OR_CREATE"),
            allInfos.map { it.mode }.toSet(),
        )
        expectedInfos.forEach { info ->
            Assert.assertEquals(listOf(info), fileData[ChronicleIndexUtil.createNameKey(info.target)])
            Assert.assertEquals(listOf(info), fileData[ChronicleIndexUtil.createNameTypeKey(info.target, "l_cluster_vessel")])
        }
    }

    @Test
    fun test_AllSixModes_FaultToleranceBoundaries() {
        // Arrange: 验证空模式、空目标、无冒号、标量值、未知模式、参数化模式/目标及嵌套属性均被忽略
        configureMarkedFile("features/index/common/l_cluster/vessels/02_all_modes_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert
        val ignoredTargets = listOf(
            "empty_mode_ignored",
            "",
            "INJECT_NO_COLON",
            "scalar_ignored",
            "unknown_ignored",
            "param_mode_ignored",
            "param_\$TARGET\$_ignored",
            "nested_ignored",
        )
        ignoredTargets.forEach { target ->
            Assert.assertNull("Expected target `$target` to be ignored", fileData[ChronicleIndexUtil.createNameKey(target)])
        }
    }

    // endregion

    // region Different Types

    @Test
    fun test_DifferentTypes_ByFilePath() {
        // Arrange: 不同路径对应不同类型
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")
        val psiFile = myFixture.file

        val properties = PsiTreeUtil.findChildrenOfType(psiFile, ParadoxScriptProperty::class.java)
        val injectShared = properties.single { it.name == "INJECT:shared_name" }
        val injectConfiscate = properties.single { it.name == "INJECT:confiscate" }
        val expectedInfos = listOf(
            ParadoxDefinitionInjectionIndexInfo("INJECT", "shared_name", "glyph_seal", injectShared.startOffset, gameType),
            ParadoxDefinitionInjectionIndexInfo("INJECT", "confiscate", "glyph_seal", injectConfiscate.startOffset, gameType),
        )

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert
        Assert.assertEquals(expectedInfos, fileData[ChronicleIndexUtil.createAllKey()])
        Assert.assertEquals(expectedInfos, fileData[ChronicleIndexUtil.createTypeKey("glyph_seal")])
        Assert.assertEquals(listOf(expectedInfos[0]), fileData[ChronicleIndexUtil.createNameTypeKey("shared_name", "glyph_seal")])
    }

    // endregion

    // region Cross-File Aggregation

    @Test
    fun test_CrossFileAggregation_ByTarget() {
        // Arrange: 同一 target 出现在不同类型的文件中
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val sharedInfos = FileBasedIndex.getInstance()
            .getValues(ChronicleIndexKeys.DefinitionInjection, ChronicleIndexUtil.createNameKey("shared_name"), scope).flatten()

        // Assert: "shared_name" 出现在 l_cluster_vessel（TRY_INJECT）和 glyph_seal（INJECT）两种类型中
        Assert.assertEquals(2, sharedInfos.size)
        Assert.assertEquals(setOf("l_cluster_vessel", "glyph_seal"), sharedInfos.map { it.type }.toSet())
    }

    @Test
    fun test_CrossFileAggregation_ByType() {
        // Arrange: 跨文件按类型聚合
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        configureMarkedFile("features/index/common/empty_tome/glyphs/01_inject.txt")

        // Act
        val scope = GlobalSearchScope.projectScope(project)
        val allInfos = FileBasedIndex.getInstance().getValues(ChronicleIndexKeys.DefinitionInjection, ChronicleIndexUtil.createAllKey(), scope).flatten()

        // Assert: l_cluster_vessel(4) + glyph_seal(2) = 6
        Assert.assertEquals(6, allInfos.size)
        Assert.assertEquals(setOf("l_cluster_vessel", "glyph_seal"), allInfos.map { it.type }.toSet())
    }

    // endregion

    // region Edge Cases

    @Test
    fun test_NoMatchedTypeConfig() {
        // Arrange: 路径无匹配的类型规则
        configureMarkedFile("features/index/common/empty_tome/unindexed_pages/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert
        Assert.assertTrue("fileData=$fileData", fileData.isEmpty())
    }

    @Test
    fun test_WrongExtension() {
        // Arrange: 扩展名不匹配（规则要求 .dat，实际为 .txt）
        configureMarkedFile("features/index/common/empty_tome/forbidden_seals/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert
        Assert.assertTrue("fileData=$fileData", fileData.isEmpty())
    }

    @Test
    fun test_EmptyTarget_Ignored() {
        // Arrange: target 为空的注入表达式（如 "INJECT: = {}"）
        configureMarkedFile("features/index/common/empty_tome/glyphs/02_blank_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert
        Assert.assertTrue("fileData=$fileData", fileData.isEmpty())
    }

    @Test
    fun test_ElementOffset() {
        // Arrange: 验证 elementOffset 互不相同且有序
        configureMarkedFile("features/index/common/l_cluster/vessels/01_inject.txt")
        val psiFile = myFixture.file

        // Act
        val fileData = FileBasedIndex.getInstance().getFileData(ChronicleIndexKeys.DefinitionInjection, psiFile.virtualFile, project)

        // Assert
        val allInfos = fileData[ChronicleIndexUtil.createAllKey()].orEmpty()
        val offsets = allInfos.map { it.elementOffset }
        Assert.assertEquals(4, offsets.size)
        Assert.assertEquals(offsets.toSet().size, offsets.size) // 互不相同
        Assert.assertTrue(offsets.all { it >= 0 })
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): String {
        markFileInfo(gameType, path)
        myFixture.configureByFile(testDataPath)
        return path
    }
}
