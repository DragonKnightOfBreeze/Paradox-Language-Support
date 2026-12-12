package icu.windea.pls.model.constraints

import icu.windea.pls.model.paths.ParadoxPath
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * @see ParadoxPathConstraint
 */
@RunWith(Parameterized::class)
class ParadoxPathConstraintTest(
    private val constraint: ParadoxPathConstraint,
    private val rawPath: String,
    private val expected: Boolean,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}({1}) -> {2}")
        fun data(): List<Array<Any>> = listOf(
            arrayOf(ParadoxPathConstraint.InLocalisationPath, "localisation/english/a.yml", true),
            arrayOf(ParadoxPathConstraint.InLocalisationPath, "localization_synced/a.yml", true),
            arrayOf(ParadoxPathConstraint.InLocalisationPath, "common/a.txt", false),
            arrayOf(ParadoxPathConstraint.InNormalLocalisationPath, "localisation/a.yml", true),
            arrayOf(ParadoxPathConstraint.InNormalLocalisationPath, "localisation_synced/a.yml", false),
            arrayOf(ParadoxPathConstraint.InSyncedLocalisationPath, "localization_synced/a.yml", true),
            arrayOf(ParadoxPathConstraint.InSyncedLocalisationPath, "localization/a.yml", false),
            arrayOf(ParadoxPathConstraint.ModDescriptorFile, "descriptor.mod", true),
            arrayOf(ParadoxPathConstraint.ModDescriptorFile, "sub/descriptor.mod", true),
            arrayOf(ParadoxPathConstraint.ModDescriptorFile, "other.mod", false),
            arrayOf(ParadoxPathConstraint.ScriptFile, "common/buildings/00_b.txt", true),
            arrayOf(ParadoxPathConstraint.ScriptFile, "localisation/00_b.txt", false),
            arrayOf(ParadoxPathConstraint.CsvFile, "common/data.csv", true),
            arrayOf(ParadoxPathConstraint.CsvFile, "localisation/data.csv", false),
            arrayOf(ParadoxPathConstraint.LocalisationFile, "localisation/l_english.yml", true),
            arrayOf(ParadoxPathConstraint.LocalisationFile, "common/l_english.yml", false),
            arrayOf(ParadoxPathConstraint.ForDefine, "common/defines/00_defines.txt", true),
            arrayOf(ParadoxPathConstraint.ForDefine, "common/defines/00_defines.yml", false),
            arrayOf(ParadoxPathConstraint.ForScriptedVariable, "common/scripted_variables/00_vars.txt", true),
            arrayOf(ParadoxPathConstraint.ForInlineScript, "common/inline_scripts/foo/bar.txt", true),
            arrayOf(ParadoxPathConstraint.ForEvent, "events/00_events.txt", true),
            arrayOf(ParadoxPathConstraint.SpecialScriptFile, "common/inline_scripts/a.txt", true),
            arrayOf(ParadoxPathConstraint.SpecialScriptFile, "common/traits/a.txt", false),
            arrayOf(ParadoxPathConstraint.AcceptInlineScriptUsage, "common/buildings/a.txt", true),
            arrayOf(ParadoxPathConstraint.AcceptInlineScriptUsage, "common/defines/a.txt", false),
            arrayOf(ParadoxPathConstraint.AcceptDefinitionInjection, "common/traits/a.txt", true),
            arrayOf(ParadoxPathConstraint.AcceptDefinitionInjection, "common/scripted_variables/a.txt", false),
        )
    }

    @Test
    fun test_matchesPathConstraint() {
        val path = ParadoxPath.resolve(rawPath)
        Assert.assertEquals(expected, path matchesBy constraint)
        Assert.assertEquals(expected, constraint.test(path))
    }
}
