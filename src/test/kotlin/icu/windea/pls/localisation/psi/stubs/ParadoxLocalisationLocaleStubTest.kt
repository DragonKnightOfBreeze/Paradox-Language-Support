package icu.windea.pls.localisation.psi.stubs

import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxLocalisationType
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxLocalisationLocaleStub
 */
class ParadoxLocalisationLocaleStubTest {
    @Test
    fun toString_usesLocaleStubName() {
        val fileStub = ParadoxLocalisationFileStub.create(null, ParadoxLocalisationType.Normal, ParadoxGameType.Stellaris)
        val listStub = ParadoxLocalisationPropertyListStub.create(fileStub, "l_english")
        val localeStub = ParadoxLocalisationLocaleStub.create(listStub)
        Assert.assertEquals("ParadoxLocalisationLocaleStub(locale=l_english, gameType=Stellaris)", localeStub.toString())
    }
}
