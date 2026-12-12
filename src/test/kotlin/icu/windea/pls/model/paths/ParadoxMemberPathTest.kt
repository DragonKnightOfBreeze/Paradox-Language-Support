package icu.windea.pls.model.paths

import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxMemberPath
 */
class ParadoxMemberPathTest {
    @Test
    fun resolveEmpty_and_blankInput() {
        val empty = ParadoxMemberPath.resolveEmpty()
        Assert.assertTrue(empty.isEmpty())
        Assert.assertFalse(empty.isNotEmpty())
        Assert.assertEquals(0, empty.length)
        Assert.assertSame(empty, ParadoxMemberPath.resolve(""))
        Assert.assertSame(empty, ParadoxMemberPath.resolve(emptyList()))
        Assert.assertSame(empty, empty.normalize())
    }

    @Test
    fun resolve_handlesEscapedSlashSegmentsAndLazyPath() {
        val fromPath = ParadoxMemberPath.resolve("k1/a\\/b/-")
        Assert.assertEquals(listOf("k1", "a/b", "-"), fromPath.subPaths)
        Assert.assertEquals("a/b", fromPath.get(1))
        Assert.assertEquals("", fromPath.get(10))

        val fromSubPaths = ParadoxMemberPath.resolve(listOf("k1", "a/b", "-"))
        Assert.assertEquals("k1/a\\/b/-", fromSubPaths.path)
        Assert.assertEquals(fromPath, fromSubPaths)
        Assert.assertEquals(fromPath.hashCode(), fromSubPaths.hashCode())
    }

    @Test
    fun normalize_resolve_and_relativize() {
        val base = ParadoxMemberPath.resolve("option/ai_chance")
        val suffix = ParadoxMemberPath.resolve("factor")
        val full = base.resolve(suffix)!!.normalize()
        Assert.assertEquals("option/ai_chance/factor", full.toString())
        Assert.assertSame(full, full.normalize())
        Assert.assertEquals(suffix, base.relativize(full))

        val wildcard = ParadoxMemberPath.resolve("option/*")
        Assert.assertEquals(suffix, wildcard.relativize(full, wildcard = "*"))
        Assert.assertNull(ParadoxMemberPath.resolve("other").relativize(full))
    }
}
