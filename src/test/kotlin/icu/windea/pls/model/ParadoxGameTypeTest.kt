package icu.windea.pls.model

import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * @see ParadoxGameType
 */
@RunWith(Enclosed::class)
class ParadoxGameTypeTest {
    class UnitTests {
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
            for (gameType in ParadoxGameType.entries) {
                val encoded = gameType.optimized()
                Assert.assertEquals(gameType, ParadoxGameType.deoptimized(encoded))
            }
        }
    }

    @RunWith(Parameterized::class)
    class IdLookupTests(
        private val id: String,
        private val expected: ParadoxGameType,
    ) {
        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0} -> {1}")
            fun data(): List<Array<Any>> = ParadoxGameType.entries.map { arrayOf(it.id, it) }
        }

        @Test
        fun get_resolvesById() {
            Assert.assertEquals(expected, ParadoxGameType.get(id))
            if (expected == ParadoxGameType.Core) {
                Assert.assertNull(ParadoxGameType.getSpecific(id))
            } else {
                Assert.assertEquals(expected, ParadoxGameType.getSpecific(id))
            }
        }
    }
}
