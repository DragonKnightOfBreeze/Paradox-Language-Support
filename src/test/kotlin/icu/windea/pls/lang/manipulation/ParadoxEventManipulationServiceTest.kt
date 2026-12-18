package icu.windea.pls.lang.manipulation

import com.intellij.openapi.util.TextRange
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxEventManipulationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxEventManipulationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Eu5)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Namespace Extraction

    @Test
    fun testGetNamespaceFromEventNamespaceDeclaration_validAndInvalid() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            namespace = foo
            namespace = "bar"
            namespace = { nested = 1 }
            """.trimIndent()
        ) as ParadoxScriptFile

        val props = file.properties().toList()
        Assert.assertEquals("foo", ParadoxEventManipulationService.getNamespaceFromEventNamespaceDeclaration(props[0]))
        Assert.assertEquals("bar", ParadoxEventManipulationService.getNamespaceFromEventNamespaceDeclaration(props[1]))
        Assert.assertNull(ParadoxEventManipulationService.getNamespaceFromEventNamespaceDeclaration(props[2]))
    }

    @Test
    fun testGetNamespaceFromEventDeclaration_stellarisAndEu5() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val stellarisFile = myFixture.configureByText(
            "test_events.txt",
            """
            namespace = foo
            event = {
                id = foo.1
            }
            event = {
                id = ".1"
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val stellarisEvents = stellarisFile.properties().drop(1).toList()
        Assert.assertEquals("foo", ParadoxEventManipulationService.getNamespaceFromEventDeclaration(stellarisEvents[0]))
        Assert.assertNull(ParadoxEventManipulationService.getNamespaceFromEventDeclaration(stellarisEvents[1]))

        markFileInfo(ParadoxGameType.Eu5, "events/test_events_eu5.txt")
        val eu5File = myFixture.configureByText(
            "test_events_eu5.txt",
            """
            namespace = bar
            bar.10 = {
                type = country_event
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val eu5Event = eu5File.properties().drop(1).first()
        Assert.assertEquals("bar", ParadoxEventManipulationService.getNamespaceFromEventDeclaration(eu5Event))
    }

    @Test
    fun testGetNamespaceRangeInFromEventId_cases() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            a = foo.1
            b = "bar.2"
            c = nodot
            d = ".1"
            e = ".2"
            """.trimIndent()
        ) as ParadoxScriptFile
        val values = file.properties().map { it.propertyValue as ParadoxScriptString }.toList()
        Assert.assertEquals(TextRange.create(0, 3), ParadoxEventManipulationService.getNamespaceRangeInFromEventId(values[0]))
        Assert.assertEquals(TextRange.create(1, 4), ParadoxEventManipulationService.getNamespaceRangeInFromEventId(values[1]))
        Assert.assertNull(ParadoxEventManipulationService.getNamespaceRangeInFromEventId(values[2]))
        Assert.assertNull(ParadoxEventManipulationService.getNamespaceRangeInFromEventId(values[3]))
        Assert.assertNull(ParadoxEventManipulationService.getNamespaceRangeInFromEventId(values[4]))
    }

    // endregion

    // region Event Declaration Lookup

    @Test
    fun testGetEventDeclarationFromEventId_stellaris() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            namespace = foo
            event = {
                id = foo.1
                other = foo.2
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val eventProp = file.properties().drop(1).first()
        val idValue = eventProp.properties().first { it.name == "id" }.propertyValue as ParadoxScriptString
        val otherValue = eventProp.properties().first { it.name == "other" }.propertyValue as ParadoxScriptString

        Assert.assertEquals(eventProp, ParadoxEventManipulationService.getEventDeclarationFromEventId(idValue))
        Assert.assertNull(ParadoxEventManipulationService.getEventDeclarationFromEventId(otherValue))
        Assert.assertNull(ParadoxEventManipulationService.getEventDeclarationFromEventId(eventProp.propertyKey))
        Assert.assertNull(ParadoxEventManipulationService.getEventDeclarationFromEventId(idValue, ParadoxGameType.Core))
    }

    @Test
    fun testGetEventDeclarationAndCandidateFromEventId_eu5() {
        markFileInfo(ParadoxGameType.Eu5, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            namespace = foo
            foo.1 = {
                type = country_event
                nested = {
                    sub = 1
                }
            }
            standalone_token
            """.trimIndent()
        ) as ParadoxScriptFile
        val eventProp = file.properties().drop(1).first()
        val nestedKey = eventProp.properties().first { it.name == "nested" }.propertyKey
        val rootString = file.block!!.valueList.first() as ParadoxScriptString

        Assert.assertEquals(eventProp, ParadoxEventManipulationService.getEventDeclarationFromEventId(eventProp.propertyKey))
        Assert.assertNull(ParadoxEventManipulationService.getEventDeclarationFromEventId(nestedKey))
        Assert.assertNull(ParadoxEventManipulationService.getEventDeclarationFromEventId(rootString))
        Assert.assertEquals(rootString, ParadoxEventManipulationService.getEventDeclarationCandidateFromEventId(rootString))
        Assert.assertNull(ParadoxEventManipulationService.getEventDeclarationCandidateFromEventId(rootString, ParadoxGameType.Core))
    }

    // endregion

    // region Sequential vs Mixed Namespace Binding

    @Test
    fun testGetBoundNamespaceDeclarationsFromEventDeclaration_sequential() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            event = { id = early.1 }
            namespace = foo
            event = { id = foo.1 }
            namespace = bar
            event = { id = bar.1 }
            namespace = { invalid = 1 }
            event = { id = after_invalid.1 }
            """.trimIndent()
        ) as ParadoxScriptFile

        val props = file.properties().toList()
        val earlyEvent = props[0]
        val nsFoo = props[1]
        val fooEvent = props[2]
        val nsBar = props[3]
        val barEvent = props[4]
        val afterInvalidEvent = props[6]

        Assert.assertTrue(ParadoxEventManipulationService.getBoundNamespaceDeclarationsFromEventDeclaration(earlyEvent).isEmpty())
        Assert.assertEquals(listOf(nsFoo), ParadoxEventManipulationService.getBoundNamespaceDeclarationsFromEventDeclaration(fooEvent))
        Assert.assertEquals(listOf(nsBar), ParadoxEventManipulationService.getBoundNamespaceDeclarationsFromEventDeclaration(barEvent))
        // `namespace = { invalid = 1 }` is not an event_namespace definition, so sequential lookup falls back to `nsBar`
        Assert.assertEquals(listOf(nsBar), ParadoxEventManipulationService.getBoundNamespaceDeclarationsFromEventDeclaration(afterInvalidEvent))
        Assert.assertTrue(ParadoxEventManipulationService.getBoundNamespaceDeclarationsFromEventDeclaration(fooEvent, ParadoxGameType.Core).isEmpty())
    }

    @Test
    fun testGetBoundNamespaceDeclarationsFromEventDeclaration_jominiMixed() {
        markFileInfo(ParadoxGameType.Eu5, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            foo.1 = { type = country_event }
            namespace = foo
            bar.1 = { type = country_event }
            namespace = bar
            """.trimIndent()
        ) as ParadoxScriptFile

        val props = file.properties().toList()
        val fooEvent = props[0]
        val nsFoo = props[1]
        val nsBar = props[3]

        val bound = ParadoxEventManipulationService.getBoundNamespaceDeclarationsFromEventDeclaration(fooEvent)
        Assert.assertEquals(listOf(nsFoo, nsBar), bound)
    }

    @Test
    fun testGetBoundEventDeclarationsInFile_sequential() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            event = { id = unbound.1 }
            namespace = foo
            event = { id = foo.1 }
            event = { id = other.1 }
            namespace = empty_ns
            namespace = ""
            event = { id = after_empty.1 }
            """.trimIndent()
        ) as ParadoxScriptFile

        val props = file.properties().toList()
        val map = ParadoxEventManipulationService.getBoundEventDeclarationsInFile(file)
        Assert.assertEquals(listOf(props[0], props[6]), map[""])
        Assert.assertEquals(listOf(props[2], props[3]), map["foo"])
        Assert.assertEquals(emptyList<ParadoxScriptProperty>(), map["empty_ns"])
        Assert.assertTrue(ParadoxEventManipulationService.getBoundEventDeclarationsInFile(file, ParadoxGameType.Core).isEmpty())
    }

    @Test
    fun testGetBoundEventDeclarationsInFile_jominiMixed() {
        markFileInfo(ParadoxGameType.Eu5, "events/test_events.txt")
        val file = myFixture.configureByText(
            "test_events.txt",
            """
            foo.1 = { type = country_event }
            missing.1 = { type = country_event }
            namespace = foo
            namespace = bar
            bar.1 = { type = country_event }
            """.trimIndent()
        ) as ParadoxScriptFile

        val props = file.properties().toList()
        val map = ParadoxEventManipulationService.getBoundEventDeclarationsInFile(file)
        // Bound namespaces (even declared after the event) are removed from the mismatch map; unbound events gather under ""
        Assert.assertFalse(map.containsKey("foo"))
        Assert.assertFalse(map.containsKey("bar"))
        Assert.assertEquals(listOf(props[1]), map[""])
    }

    @Test
    fun testIsMissingEventNamespaceDeclarationInFile() {
        markFileInfo(ParadoxGameType.Stellaris, "events/no_ns.txt")
        val withoutNs = myFixture.configureByText(
            "no_ns.txt",
            """
            event = { id = foo.1 }
            """.trimIndent()
        ) as ParadoxScriptFile
        Assert.assertTrue(ParadoxEventManipulationService.isMissingEventNamespaceDeclarationInFile(withoutNs))

        markFileInfo(ParadoxGameType.Stellaris, "events/with_ns.txt")
        val withNs = myFixture.configureByText(
            "with_ns.txt",
            """
            namespace = foo
            event = { id = foo.1 }
            """.trimIndent()
        ) as ParadoxScriptFile
        Assert.assertFalse(ParadoxEventManipulationService.isMissingEventNamespaceDeclarationInFile(withNs))
    }

    // endregion
}
