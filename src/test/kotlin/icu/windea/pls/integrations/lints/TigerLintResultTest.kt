package icu.windea.pls.integrations.lints

import com.intellij.testFramework.LightVirtualFile
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.integrations.lints.TigerLintResult.Confidence
import icu.windea.pls.integrations.lints.TigerLintResult.Item
import icu.windea.pls.integrations.lints.TigerLintResult.Location
import icu.windea.pls.integrations.lints.TigerLintResult.Severity
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see TigerLintResult
 * @see TigerLintRequest
 */
@RunWith(JUnit4::class)
class TigerLintResultTest {
    private fun sampleRequest(workingDir: String = "w1", rootName: String = "root1"): TigerLintRequest {
        return TigerLintRequest(
            name = "ck3-tiger",
            gameType = ParadoxGameType.Ck3,
            executablePath = Path.of("tools/ck3-tiger"),
            confPath = Path.of("mod/ck3-tiger.conf"),
            workingDirectory = Path.of(workingDir),
            rootFile = LightVirtualFile(rootName),
            gamePath = Path.of("game"),
            modPath = Path.of("mod"),
            outputPath = Path.of("out/result.json"),
        )
    }

    @Test
    fun itemGroups_splitsMultiLocationItemsAndNormalizesPaths() {
        val req = sampleRequest()
        val locA1 = Location(path = "common\\traits\\00_traits.txt", from = "MOD", fullpath = "/m/common/traits/00_traits.txt", linenr = 10)
        val locA2 = Location(path = "common/traits/00_traits.txt", from = "MOD", fullpath = "/m/common/traits/00_traits.txt", linenr = 20)
        val locB1 = Location(path = "events/test.txt", from = "MOD", fullpath = "/m/events/test.txt", linenr = 5)
        val crossFileItem = Item(
            severity = Severity.WARNING,
            confidence = Confidence.REASONABLE,
            key = "missing-item",
            message = "Missing target",
            locations = listOf(locA1, locA2, locB1),
        )
        val singleFileItem = Item(
            severity = Severity.ERROR,
            confidence = Confidence.STRONG,
            key = "syntax",
            message = "Syntax error",
            locations = listOf(Location(path = "common\\traits\\00_traits.txt", from = "MOD", fullpath = "/m/a", linenr = 1)),
        )

        val result = TigerLintResult(request = req, items = listOf(crossFileItem, singleFileItem))
        Assert.assertEquals(setOf("common/traits/00_traits.txt", "events/test.txt"), result.itemGroups.keys)

        val traitsResult = result.fromPath("common/traits/00_traits.txt")!!
        Assert.assertEquals(2, traitsResult.items.size)
        val splitCross = traitsResult.items.first { it.key == "missing-item" }
        Assert.assertEquals(listOf(locA1, locA2), splitCross.locations)

        val eventsResult = result.fromPath("events/test.txt")!!
        Assert.assertEquals(1, eventsResult.items.size)
        Assert.assertEquals(listOf(locB1), eventsResult.items.single().locations)

        Assert.assertNull(result.fromPath("nonexistent.txt"))
        Assert.assertTrue(TigerLintResult(req).itemGroups.isEmpty())
    }

    @Test
    fun items_deserializeTigerJsonPayload() {
        val json = """
            [
              {
                "severity": "untidy",
                "confidence": "weak",
                "key": "unused-loc",
                "message": "Unused localisation",
                "locations": [
                  {
                    "path": "localization/test_l_english.yml",
                    "from": "MOD",
                    "fullpath": "/mod/localization/test_l_english.yml",
                    "linenr": 3,
                    "column": 2,
                    "length": 10
                  }
                ]
              }
            ]
        """.trimIndent()
        val items = JsonService.read<List<Item>>(json)
        Assert.assertEquals(1, items.size)
        Assert.assertEquals(Severity.UNTIDY, items[0].severity)
        Assert.assertEquals(Confidence.WEAK, items[0].confidence)
        Assert.assertEquals(3, items[0].locations.single().linenr)
    }

    @Test
    fun fromPath_normalizesInputPathLikeItemGroupKeys() {
        val req = sampleRequest()
        val loc = Location(path = "common/traits/00_traits.txt", from = "MOD", fullpath = "/m/common/traits/00_traits.txt", linenr = 1)
        val item = Item(severity = Severity.WARNING, confidence = Confidence.REASONABLE, key = "missing-item", locations = listOf(loc))
        val result = TigerLintResult(request = req, items = listOf(item))

        Assert.assertNotNull(result.fromPath("common/traits/00_traits.txt"))
        Assert.assertNotNull(result.fromPath("common\\traits\\00_traits.txt"))
        Assert.assertNull(result.fromPath("common\\traits\\missing.txt"))
    }

    @Test
    fun tigerLintRequest_equalityIgnoresWorkingDirectoryAndRootFile() {
        val req1 = sampleRequest(workingDir = "dirA", rootName = "modA")
        val req2 = sampleRequest(workingDir = "dirB", rootName = "modB")
        val reqDiffGame = req1.copy(gameType = ParadoxGameType.Vic3)

        Assert.assertEquals(req1, req2)
        Assert.assertEquals(req1.hashCode(), req2.hashCode())
        Assert.assertNotEquals(req1, reqDiffGame)
    }
}
