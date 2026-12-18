package icu.windea.pls.base.data

import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ChronicleJsonService
 */
@RunWith(JUnit4::class)
class ChronicleJsonServiceTest {
    @Test
    fun gameTypeMetadataList_loadsBuiltInEntries() {
        val entries = ChronicleJsonService.gameTypeMetadataList
        Assert.assertTrue(entries.isNotEmpty())
        val gameTypes = entries.map { it.gameType }
        Assert.assertEquals(gameTypes.size, gameTypes.toSet().size)
        Assert.assertTrue(ParadoxGameType.Stellaris in gameTypes)
        Assert.assertTrue(ParadoxGameType.Ck3 in gameTypes)
        Assert.assertTrue(ParadoxGameType.Hoi4 in gameTypes)
        entries.forEach { entry ->
            Assert.assertNotEquals(ParadoxGameType.Core, entry.gameType)
            Assert.assertTrue(entry.gameMainEntries.isNotEmpty())
            Assert.assertTrue(entry.modMainEntries.isNotEmpty())
        }
    }

    @Test
    fun configGroupDataList_loadsBuiltInEntries() {
        val entries = ChronicleJsonService.configGroupDataList
        Assert.assertTrue(entries.isNotEmpty())
        val gameTypes = entries.map { it.gameType }
        Assert.assertEquals(gameTypes.size, gameTypes.toSet().size)
        Assert.assertTrue(ParadoxGameType.Core in gameTypes)
        val core = entries.first { it.gameType == ParadoxGameType.Core }
        Assert.assertTrue("scripted_trigger" in core.typesSupportScope)
        Assert.assertTrue("trigger" in core.aliasNamesSupportScope)
    }
}
