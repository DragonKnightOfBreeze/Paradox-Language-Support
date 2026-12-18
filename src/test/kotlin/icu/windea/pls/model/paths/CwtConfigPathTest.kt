package icu.windea.pls.model.paths

import org.junit.Assert
import org.junit.Test

/**
 * @see CwtConfigPath
 */
class CwtConfigPathTest {
    @Test
    fun resolveEmpty_and_blankInput() {
        val empty = CwtConfigPath.resolveEmpty()
        Assert.assertTrue(empty.isEmpty())
        Assert.assertFalse(empty.isNotEmpty())
        Assert.assertEquals(0, empty.length)
        Assert.assertEquals("", empty.path)
        Assert.assertSame(empty, CwtConfigPath.resolve(""))
        Assert.assertSame(empty, CwtConfigPath.resolve(emptyList()))
        Assert.assertSame(empty, empty.normalize())
    }

    @Test
    fun resolve_unescapesAndReEscapesSlashSegments() {
        val fromPath = CwtConfigPath.resolve("a\\/b/c")
        Assert.assertEquals(listOf("a/b", "c"), fromPath.subPaths)
        Assert.assertEquals(2, fromPath.length)
        Assert.assertEquals("a/b", fromPath.get(0))
        Assert.assertEquals("", fromPath.get(5))

        val fromSubPaths = CwtConfigPath.resolve(listOf("a/b", "c"))
        Assert.assertEquals("a\\/b/c", fromSubPaths.path)
        Assert.assertEquals(fromPath, fromSubPaths)
        Assert.assertEquals(fromPath.hashCode(), fromSubPaths.hashCode())
    }

    @Test
    fun normalize_internsAndPreservesEquality() {
        val path = CwtConfigPath.resolve("types/type[event]/name")
        val normalized = path.normalize()
        Assert.assertEquals(path, normalized)
        Assert.assertEquals(path.path, normalized.path)
        Assert.assertSame(normalized, normalized.normalize())
    }

    @Test
    fun resolve_and_relativize_handleEmptyPrefixAndWildcard() {
        val base = CwtConfigPath.resolve("types/type")
        val child = CwtConfigPath.resolve("subtype/name")
        val combined = base.resolve(child)!!
        Assert.assertEquals("types/type/subtype/name", combined.path)
        Assert.assertEquals(child, base.relativize(combined))
        Assert.assertSame(base, base.resolve(CwtConfigPath.resolveEmpty()))
        Assert.assertEquals(child, CwtConfigPath.resolveEmpty().relativize(child))

        val wildcardBase = CwtConfigPath.resolve("types/*")
        Assert.assertEquals(CwtConfigPath.resolve("subtype/name"), wildcardBase.relativize(combined, wildcard = "*"))
        Assert.assertNull(CwtConfigPath.resolve("other").relativize(combined))
    }
}
