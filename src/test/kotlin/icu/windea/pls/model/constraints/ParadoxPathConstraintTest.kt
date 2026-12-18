package icu.windea.pls.model.constraints

import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxPathConstraint
 */
class ParadoxPathConstraintTest {
    @Test
    fun test_matchesPathConstraint() {
        val cases = listOf(
            Triple(ParadoxPathConstraint.InLocalisationPath, "localisation/english/a.yml", true),
            Triple(ParadoxPathConstraint.InLocalisationPath, "localization_synced/a.yml", true),
            Triple(ParadoxPathConstraint.InLocalisationPath, "common/a.txt", false),
            Triple(ParadoxPathConstraint.InNormalLocalisationPath, "localisation/a.yml", true),
            Triple(ParadoxPathConstraint.InNormalLocalisationPath, "localisation_synced/a.yml", false),
            Triple(ParadoxPathConstraint.InSyncedLocalisationPath, "localization_synced/a.yml", true),
            Triple(ParadoxPathConstraint.InSyncedLocalisationPath, "localization/a.yml", false),
            Triple(ParadoxPathConstraint.ModDescriptorFile, "descriptor.mod", true),
            Triple(ParadoxPathConstraint.ModDescriptorFile, "sub/descriptor.mod", true),
            Triple(ParadoxPathConstraint.ModDescriptorFile, "other.mod", false),
            Triple(ParadoxPathConstraint.ScriptFile, "common/buildings/00_b.txt", true),
            Triple(ParadoxPathConstraint.ScriptFile, "localisation/00_b.txt", false),
            Triple(ParadoxPathConstraint.CsvFile, "common/data.csv", true),
            Triple(ParadoxPathConstraint.CsvFile, "localisation/data.csv", false),
            Triple(ParadoxPathConstraint.LocalisationFile, "localisation/l_english.yml", true),
            Triple(ParadoxPathConstraint.LocalisationFile, "common/l_english.yml", false),
            Triple(ParadoxPathConstraint.ForDefine, "common/defines/00_defines.txt", true),
            Triple(ParadoxPathConstraint.ForDefine, "common/defines/00_defines.yml", false),
            Triple(ParadoxPathConstraint.ForScriptedVariable, "common/scripted_variables/00_vars.txt", true),
            Triple(ParadoxPathConstraint.ForInlineScript, "common/inline_scripts/foo/bar.txt", true),
            Triple(ParadoxPathConstraint.ForEvent, "events/00_events.txt", true),
            Triple(ParadoxPathConstraint.SpecialScriptFile, "common/inline_scripts/a.txt", true),
            Triple(ParadoxPathConstraint.SpecialScriptFile, "common/traits/a.txt", false),
            Triple(ParadoxPathConstraint.AcceptInlineScriptUsage, "common/buildings/a.txt", true),
            Triple(ParadoxPathConstraint.AcceptInlineScriptUsage, "common/defines/a.txt", false),
            Triple(ParadoxPathConstraint.AcceptDefinitionInjection, "common/traits/a.txt", true),
            Triple(ParadoxPathConstraint.AcceptDefinitionInjection, "common/scripted_variables/a.txt", false),
        )
        collectMatrixFailures("ParadoxPathConstraint matrix") {
            for ((constraint, rawPath, expected) in cases) {
                runCase("$constraint($rawPath) -> $expected") {
                    val path = ParadoxPath.resolve(rawPath)
                    Assert.assertEquals(expected, path matchesBy constraint)
                    Assert.assertEquals(expected, constraint.test(path))
                }
            }
        }
    }
}
