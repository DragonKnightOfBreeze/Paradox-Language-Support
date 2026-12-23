package icu.windea.pls.test.issues

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ThreeState
import icu.windea.pls.core.vfs.VirtualFileBomService
import icu.windea.pls.lang.vfs.ParadoxUtf8BomOptionProvider
import icu.windea.pls.lang.vfs.ParadoxFileEncodingService
import icu.windea.pls.lang.fileInfo
import icu.windea.pls.lang.inspections.script.common.IncorrectFileEncodingInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#456](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/456) 的回归测试。
 *
 * 在 Stellaris 4.6（“Corona Borealis”）中，Paradox 调整了 `common/name_lists` 下脚本文件的编码约定：
 * - 原版 `common/name_lists` 下所有命名列表脚本均已转换为无 BOM 的 UTF-8。
 * - 若命名列表文件包含 UTF-8 BOM，游戏读取时会发生解析错误或崩溃。
 *
 * 原因：
 * - `ParadoxFileEncodingService.useBom()` 对 Stellaris `common/name_lists` 无条件要求包含 BOM。
 * - `ParadoxUtf8BomOptionProvider` 在 `common/name_lists` 下新建文件时无条件写入 BOM。
 *
 * 解决方案：
 * - 对比 `gameVersion` 与 `"4.6"`，仅在 `gameVersion < 4.6` 时要求 BOM。
 * - 对于 Stellaris `>= 4.6`（或未指定 `gameVersion = null`），要求无 BOM 的 UTF-8。
 *
 * @see icu.windea.pls.lang.vfs.ParadoxFileEncodingService
 * @see icu.windea.pls.lang.vfs.ParadoxUtf8BomOptionProvider
 * @see icu.windea.pls.lang.inspections.script.common.IncorrectFileEncodingInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue456Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/456")
        myFixture.enableInspections(IncorrectFileEncodingInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testUseBom_Stellaris46() {
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris, "4.6")
        markFileInfo(rootInfo, "common/name_lists/test.txt")
        val file = myFixture.configureByText("test.txt", "name_list = {}")
        val fileInfo = file.fileInfo
        assertNotNull(fileInfo)
        // Stellaris 4.6+ name_lists should NOT use BOM
        val useBom = ParadoxFileEncodingService.useBom(file.virtualFile, fileInfo!!)
        assertEquals(false, useBom)
    }

    @Test
    fun testUseBom_Stellaris45() {
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris, "4.5")
        markFileInfo(rootInfo, "common/name_lists/test.txt")
        val file = myFixture.configureByText("test.txt", "name_list = {}")
        val fileInfo = file.fileInfo
        assertNotNull(fileInfo)
        // Stellaris < 4.6 name_lists should use BOM
        val useBom = ParadoxFileEncodingService.useBom(file.virtualFile, fileInfo!!)
        assertEquals(true, useBom)
    }

    @Test
    fun testUseBom_StellarisDefaultVersion() {
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris, null)
        markFileInfo(rootInfo, "common/name_lists/test.txt")
        val file = myFixture.configureByText("test.txt", "name_list = {}")
        val fileInfo = file.fileInfo
        assertNotNull(fileInfo)
        // Default to latest (4.6+): should NOT use BOM
        val useBom = ParadoxFileEncodingService.useBom(file.virtualFile, fileInfo!!)
        assertEquals(false, useBom)
    }

    @Test
    fun testUseBom_StellarisOtherScript() {
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris, "4.6")
        markFileInfo(rootInfo, "common/traits/00_traits.txt")
        val file = myFixture.configureByText("00_traits.txt", "trait = {}")
        val fileInfo = file.fileInfo
        assertNotNull(fileInfo)
        val useBom = ParadoxFileEncodingService.useBom(file.virtualFile, fileInfo!!)
        assertEquals(false, useBom)
    }

    @Test
    fun testUtf8BomOptionProvider() {
        val provider = ParadoxUtf8BomOptionProvider()

        val rootInfo46 = createRootInfo(ParadoxGameType.Stellaris, "4.6")
        markFileInfo(rootInfo46, "common/name_lists/test46.txt")
        val file46 = myFixture.configureByText("test46.txt", "name_list = {}")
        // 4.6+ name_lists must use UTF-8 NO BOM, so the provider should prohibit a BOM
        assertEquals(ThreeState.NO, provider.getBOMDecisionForNewUtf8File(file46.virtualFile))

        val rootInfo45 = createRootInfo(ParadoxGameType.Stellaris, "4.5")
        markFileInfo(rootInfo45, "common/name_lists/test45.txt")
        val file45 = myFixture.configureByText("test45.txt", "name_list = {}")
        assertEquals(ThreeState.YES, provider.getBOMDecisionForNewUtf8File(file45.virtualFile))

        val rootInfoDefault = createRootInfo(ParadoxGameType.Stellaris, null)
        markFileInfo(rootInfoDefault, "common/name_lists/test_default.txt")
        val fileDefault = myFixture.configureByText("test_default.txt", "name_list = {}")
        // default (latest) behaves as 4.6+: UTF-8 NO BOM
        assertEquals(ThreeState.NO, provider.getBOMDecisionForNewUtf8File(fileDefault.virtualFile))
    }

    @Test
    fun testInspection_Stellaris46WithoutBom() {
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris, "4.6")
        markFileInfo(rootInfo, "common/name_lists/test.txt")
        myFixture.configureByText("test.txt", "name_list = {}")
        myFixture.checkHighlighting()
    }

    @Test
    fun testInspection_Stellaris46WithBom() {
        val rootInfo = createRootInfo(ParadoxGameType.Stellaris, "4.6")
        markFileInfo(rootInfo, "common/name_lists/test.txt")
        val file = myFixture.configureByText("test.txt", "name_list = {}")
        VirtualFileBomService.addBom(file.virtualFile, VirtualFileBomService.utf8Bom)
        val highlights = myFixture.doHighlighting()
        assertTrue(highlights.any { it.description?.contains("BOM") == true })
    }
}
