package icu.windea.pls.model.paths

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxPath
 */
class ParadoxPathTest {
    @Test
    fun resolveEmpty_properties() {
        val empty = ParadoxPath.resolveEmpty()
        Assert.assertTrue(empty.isEmpty())
        Assert.assertFalse(empty.isNotEmpty())
        Assert.assertEquals("", empty.path)
        Assert.assertEquals("", empty.parent)
        Assert.assertEquals("", empty.root)
        Assert.assertEquals("", empty.fileName)
        Assert.assertNull(empty.fileExtension)
        Assert.assertEquals(0, empty.length)
        Assert.assertSame(empty, ParadoxPath.resolve(""))
        Assert.assertSame(empty, ParadoxPath.resolve(emptyList()))
        Assert.assertSame(empty, empty.normalize())
    }

    @Test
    fun resolve_fromPathAndSubPaths_computesMetadata() {
        val path = ParadoxPath.resolve("common/buildings/00_capital.txt")
        Assert.assertEquals("common/buildings", path.parent)
        Assert.assertEquals("common", path.root)
        Assert.assertEquals("00_capital.txt", path.fileName)
        Assert.assertEquals("txt", path.fileExtension)
        Assert.assertEquals(3, path.length)
        Assert.assertEquals("buildings", path.get(1))
        Assert.assertEquals("", path.get(99))

        val fromSubPaths = ParadoxPath.resolve(listOf("common", "buildings", "00_capital.txt"))
        Assert.assertEquals(path, fromSubPaths)
        Assert.assertEquals(path.hashCode(), fromSubPaths.hashCode())
        val normalized = path.normalize()
        Assert.assertSame(normalized, normalized.normalize())
    }

    @Test
    fun matchesParent_and_matchesExtension_variants() {
        val path = ParadoxPath.resolve("common/defines/sub/00_defines.TXT")
        Assert.assertTrue(path.matchesParent("common/defines"))
        Assert.assertFalse(path.matchesParent("common/defines", strict = true))
        Assert.assertTrue(path.matchesParent("common/defines/sub", strict = true))

        Assert.assertTrue(path.matchesExtension("txt"))
        Assert.assertFalse(path.matchesExtension("yml"))
        Assert.assertTrue(path.matchesExtensions(arrayOf("yml", "txt")))
        Assert.assertTrue(path.matchesExtensions(listOf("csv", "txt")))
        Assert.assertFalse(ParadoxPath.resolve("README").matchesExtension("txt"))
    }

    @Test
    fun resolve_and_relativize_handleWildcards() {
        val root = ParadoxPath.resolve("common")
        val sub = ParadoxPath.resolve("buildings/00_test.txt")
        val full = root.resolve(sub)!!
        Assert.assertEquals("common/buildings/00_test.txt", full.path)
        Assert.assertEquals(sub, root.relativize(full))
        Assert.assertEquals(ParadoxPath.resolve("00_test.txt"), ParadoxPath.resolve("common/*").relativize(full, wildcard = "*"))
        Assert.assertNull(ParadoxPath.resolve("events").relativize(full))
    }
}
