package icu.windea.pls.model.constraints

import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxGameTypeConstraint
 */
class ParadoxGameTypeConstraintTest {
    @Test
    fun specific_excludesCore() {
        Assert.assertFalse(ParadoxGameType.Core matchesBy ParadoxGameTypeConstraint.Specific)
        Assert.assertTrue(ParadoxGameType.Stellaris matchesBy ParadoxGameTypeConstraint.Specific)
        Assert.assertEquals(ParadoxGameType.getAllSpecific(), ParadoxGameTypeConstraint.Specific.list())
    }

    @Test
    fun jominiBased_and_metadataPartition_coverSpecificGames() {
        val jomini = ParadoxGameTypeConstraint.JominiBased.list()
        Assert.assertEquals(listOf(ParadoxGameType.Ck3, ParadoxGameType.Vic3, ParadoxGameType.Eu5), jomini)
        Assert.assertTrue(ParadoxGameType.Ck3 matchesBy ParadoxGameTypeConstraint.JominiBased)
        Assert.assertFalse(ParadoxGameType.Stellaris matchesBy ParadoxGameTypeConstraint.JominiBased)

        val metaJson = ParadoxGameTypeConstraint.MetadataJsonUsed.list()
        val descriptorMod = ParadoxGameTypeConstraint.DescriptorModUsed.list()
        Assert.assertEquals(listOf(ParadoxGameType.Vic3, ParadoxGameType.Eu5), metaJson)
        Assert.assertTrue((metaJson intersect descriptorMod.toSet()).isEmpty())
        Assert.assertEquals(ParadoxGameType.getAllSpecific().toSet(), (metaJson + descriptorMod).toSet())
    }
}
