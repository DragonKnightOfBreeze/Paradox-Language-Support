package icu.windea.pls.model

import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxFileGroup
 */
class ParadoxFileGroupTest {
    @Test
    fun resolve_returnsExpectedFileGroup() {
        val cases = listOf(
            "descriptor.mod" to ParadoxFileGroup.ModDescriptor,
            "sub/descriptor.mod" to ParadoxFileGroup.ModDescriptor,
            "common/buildings/00_buildings.txt" to ParadoxFileGroup.Script,
            "interface/icons.gfx" to ParadoxFileGroup.Script,
            "localisation/english/l_english.yml" to ParadoxFileGroup.Localisation,
            "localization/simp_chinese/l_simp_chinese.yml" to ParadoxFileGroup.Localisation,
            "localisation_synced/l_english.yml" to ParadoxFileGroup.Localisation,
            "common/weapon_templates/weapons.csv" to ParadoxFileGroup.Csv,
            "localisation/english/table.csv" to ParadoxFileGroup.Other,
            "gfx/models/ship.png" to ParadoxFileGroup.Other,
        )
        collectMatrixFailures("ParadoxFileGroup resolve matrix") {
            for ((rawPath, expected) in cases) {
                runCase("$rawPath -> $expected") {
                    Assert.assertEquals(expected, ParadoxFileGroup.resolve(ParadoxPath.resolve(rawPath)))
                }
            }
        }
    }

    @Test
    fun resolvePossible_returnsExpectedFileGroup() {
        val cases = listOf(
            "descriptor.mod" to ParadoxFileGroup.ModDescriptor,
            "Descriptor.mod" to ParadoxFileGroup.Other,
            "other.mod" to ParadoxFileGroup.Other,
            "00_test.txt" to ParadoxFileGroup.Script,
            "00_test.GUI" to ParadoxFileGroup.Script,
            "l_english.yml" to ParadoxFileGroup.Localisation,
            "data.CSV" to ParadoxFileGroup.Csv,
            "README" to ParadoxFileGroup.Other,
            "icon.dds" to ParadoxFileGroup.Other,
        )
        collectMatrixFailures("ParadoxFileGroup resolvePossible matrix") {
            for ((fileName, expected) in cases) {
                runCase("$fileName -> $expected") {
                    Assert.assertEquals(expected, ParadoxFileGroup.resolvePossible(fileName))
                }
            }
        }
    }

    @Test
    fun toString_returnsGroupId() {
        Assert.assertEquals("mod descriptor", ParadoxFileGroup.ModDescriptor.toString())
        Assert.assertEquals("script", ParadoxFileGroup.Script.toString())
    }
}
