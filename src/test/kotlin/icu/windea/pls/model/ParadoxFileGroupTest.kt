package icu.windea.pls.model

import icu.windea.pls.model.paths.ParadoxPath
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * @see ParadoxFileGroup
 */
@RunWith(Enclosed::class)
class ParadoxFileGroupTest {
    @RunWith(Parameterized::class)
    class ResolvePathTests(
        private val rawPath: String,
        private val expected: ParadoxFileGroup,
    ) {
        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0} -> {1}")
            fun data(): List<Array<Any>> = listOf(
                arrayOf("descriptor.mod", ParadoxFileGroup.ModDescriptor),
                arrayOf("sub/descriptor.mod", ParadoxFileGroup.ModDescriptor),
                arrayOf("common/buildings/00_buildings.txt", ParadoxFileGroup.Script),
                arrayOf("interface/icons.gfx", ParadoxFileGroup.Script),
                arrayOf("localisation/english/l_english.yml", ParadoxFileGroup.Localisation),
                arrayOf("localization/simp_chinese/l_simp_chinese.yml", ParadoxFileGroup.Localisation),
                arrayOf("localisation_synced/l_english.yml", ParadoxFileGroup.Localisation),
                arrayOf("common/weapon_templates/weapons.csv", ParadoxFileGroup.Csv),
                arrayOf("localisation/english/table.csv", ParadoxFileGroup.Other),
                arrayOf("gfx/models/ship.png", ParadoxFileGroup.Other),
            )
        }

        @Test
        fun resolve_returnsExpectedFileGroup() {
            Assert.assertEquals(expected, ParadoxFileGroup.resolve(ParadoxPath.resolve(rawPath)))
        }
    }

    @RunWith(Parameterized::class)
    class ResolvePossibleTests(
        private val fileName: String,
        private val expected: ParadoxFileGroup,
    ) {
        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0} -> {1}")
            fun data(): List<Array<Any>> = listOf(
                arrayOf("descriptor.mod", ParadoxFileGroup.ModDescriptor),
                arrayOf("Descriptor.mod", ParadoxFileGroup.Other),
                arrayOf("other.mod", ParadoxFileGroup.Other),
                arrayOf("00_test.txt", ParadoxFileGroup.Script),
                arrayOf("00_test.GUI", ParadoxFileGroup.Script),
                arrayOf("l_english.yml", ParadoxFileGroup.Localisation),
                arrayOf("data.CSV", ParadoxFileGroup.Csv),
                arrayOf("README", ParadoxFileGroup.Other),
                arrayOf("icon.dds", ParadoxFileGroup.Other),
            )
        }

        @Test
        fun resolvePossible_returnsExpectedFileGroup() {
            Assert.assertEquals(expected, ParadoxFileGroup.resolvePossible(fileName))
        }
    }

    class UnitTests {
        @Test
        fun toString_returnsGroupId() {
            Assert.assertEquals("mod descriptor", ParadoxFileGroup.ModDescriptor.toString())
            Assert.assertEquals("script", ParadoxFileGroup.Script.toString())
        }
    }
}
