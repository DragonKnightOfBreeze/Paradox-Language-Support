package icu.windea.pls.model

import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxGameType
 */
class ParadoxGameTypeTest {
    @Test
    fun getAll_containsAllEntriesIncludingCore() {
        val all = ParadoxGameType.getAll()
        Assert.assertEquals(ParadoxGameType.entries, all)
        Assert.assertTrue(ParadoxGameType.Core in all)
    }

    @Test
    fun getAllSpecific_excludesCore() {
        val specific = ParadoxGameType.getAllSpecific()
        Assert.assertFalse(ParadoxGameType.Core in specific)
        Assert.assertEquals(ParadoxGameType.entries.size - 1, specific.size)
    }

    @Test
    fun get_and_getSpecific_handleCoreAndUnknownIds() {
        Assert.assertEquals(ParadoxGameType.Core, ParadoxGameType.get("core"))
        Assert.assertNull(ParadoxGameType.getSpecific("core"))
        Assert.assertNull(ParadoxGameType.get("unknown_game"))
        Assert.assertNull(ParadoxGameType.getSpecific("unknown_game"))
    }

    @Test
    fun optimized_deoptimized_roundTripAllEntries() {
        collectMatrixFailures("ParadoxGameType optimized round-trip matrix") {
            for (gameType in ParadoxGameType.entries) {
                runCase(gameType.id) {
                    val encoded = gameType.optimized()
                    Assert.assertEquals(gameType, ParadoxGameType.deoptimized(encoded))
                }
            }
        }
    }

    @Test
    fun get_resolvesById() {
        collectMatrixFailures("ParadoxGameType id lookup matrix") {
            for (expected in ParadoxGameType.entries) {
                val id = expected.id
                runCase("$id -> $expected") {
                    Assert.assertEquals(expected, ParadoxGameType.get(id))
                    if (expected == ParadoxGameType.Core) {
                        Assert.assertNull(ParadoxGameType.getSpecific(id))
                    } else {
                        Assert.assertEquals(expected, ParadoxGameType.getSpecific(id))
                    }
                }
            }
        }
    }
}
