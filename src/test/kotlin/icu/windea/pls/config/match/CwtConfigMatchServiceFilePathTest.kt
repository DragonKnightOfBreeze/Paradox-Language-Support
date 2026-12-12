package icu.windea.pls.config.match

import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.psi.SmartPsiElementPointer
import icu.windea.pls.config.config.CwtFilePathMatchableConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.paths.ParadoxPath
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 纯单测：覆盖 [CwtConfigMatchService.matchesFilePath] 的全部优先级与短路规则，使用轻量测试替身，不依赖平台夹具。
 *
 * @see CwtConfigMatchService
 */
@RunWith(JUnit4::class)
class CwtConfigMatchServiceFilePathTest {
    private class FakeFileConfig(
        override val paths: Set<String> = emptySet(),
        override val pathFile: String? = null,
        override val pathExtension: String? = null,
        override val pathStrict: Boolean = false,
        override val pathPatterns: Set<String> = emptySet(),
    ) : CwtFilePathMatchableConfig<CwtProperty>, UserDataHolderBase() {
        override val pointer: SmartPsiElementPointer<out CwtProperty> get() = error("unused")
        override val configGroup: CwtConfigGroup get() = error("unused")
        override fun toString() = "FakeFileConfig"
    }

    @Test
    fun matchesFilePath_nullFilePathReturnsTrue() {
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(FakeFileConfig(), null as String?))
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(FakeFileConfig(), null as ParadoxPath?))
    }

    @Test
    fun matchesFilePath_pathPatternMatchReturnsTrue() {
        val config = FakeFileConfig(pathPatterns = setOf("/foo/**"))
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "/foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathPatternMatchOverridesPathFileMismatch() {
        val config = FakeFileConfig(pathPatterns = setOf("/foo/**"), pathFile = "other.txt")
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "/foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathFileMismatchReturnsFalseEarly() {
        val config = FakeFileConfig(pathFile = "baz.txt")
        Assert.assertFalse(CwtConfigMatchService.matchesFilePath(config, "/foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathFileMatchReturnsTrue() {
        val config = FakeFileConfig(pathFile = "bar.txt")
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "/foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathExtensionMismatchReturnsFalse() {
        val config = FakeFileConfig(pathExtension = "png")
        Assert.assertFalse(CwtConfigMatchService.matchesFilePath(config, "/foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathExtensionMatchesIgnoringCase() {
        val config = FakeFileConfig(pathExtension = "TXT")
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "/foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathExtensionOnFileWithoutExtensionReturnsFalse() {
        val config = FakeFileConfig(pathExtension = "txt")
        Assert.assertFalse(CwtConfigMatchService.matchesFilePath(config, "noext"))
    }

    @Test
    fun matchesFilePath_pathsParentMatchReturnsTrue() {
        val config = FakeFileConfig(paths = setOf("foo"))
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathsNonMatchReturnsFalse() {
        val config = FakeFileConfig(paths = setOf("baz"))
        Assert.assertFalse(CwtConfigMatchService.matchesFilePath(config, "foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathsStrictRejectsDeeperPath() {
        val config = FakeFileConfig(paths = setOf("foo"), pathStrict = true)
        Assert.assertFalse(CwtConfigMatchService.matchesFilePath(config, "foo/sub/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathsStrictAcceptsDirectChild() {
        val config = FakeFileConfig(paths = setOf("foo"), pathStrict = true)
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_allConstraintsEmptyReturnsFalse() {
        Assert.assertFalse(CwtConfigMatchService.matchesFilePath(FakeFileConfig(), "foo/bar.txt"))
    }

    @Test
    fun matchesFilePath_pathPatternMissDoesNotBlockOtherChecks() {
        val config = FakeFileConfig(pathPatterns = setOf("/x/**"), pathFile = "bar.txt")
        Assert.assertTrue(CwtConfigMatchService.matchesFilePath(config, "foo/bar.txt"))
    }
}
