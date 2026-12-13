package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.util.ParadoxEventManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxEventService
 * @see ParadoxEventManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxEventServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Invocations, Invokers & Invoked Events

    @Test
    fun resolveInvocations_invokerAndInvokedEvents_resolveEventCallGraph() {
        markFileInfo(gameType, "events/00_events.txt")
        val eventFile = myFixture.configureByText(
            "00_events.txt",
            """
            namespace = test_ns
            country_event = {
                id = test_ns.1
                is_triggered_only = yes
                immediate = {
                    country_event = { id = test_ns.2 }
                    planet_event = { id = test_ns.3 }
                    fire_event = invalid_id
                }
            }
            country_event = {
                id = test_ns.2
                hide_window = yes
            }
            planet_event = {
                id = test_ns.3
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val events = eventFile.block!!.propertyList
        val ev1 = events[1]
        val ev2 = events[2]
        val ev3 = events[3]

        // resolveInvocations skips invalid_id
        assertEquals(setOf("test_ns.2", "test_ns.3"), ParadoxEventService.resolveInvocations(ev1))
        assertEquals(emptySet<String>(), ParadoxEventService.resolveInvocations(ev2))

        // resolveInvokedEvents
        val invoked = ParadoxEventService.resolveInvokedEvents(ev1, ParadoxDefinitionSearch.selector(project, eventFile))
        assertEquals(setOf("test_ns.2", "test_ns.3"), invoked.mapNotNull { it.definitionInfo?.name }.toSet())
        assertEquals(emptyList<Any>(), ParadoxEventService.resolveInvokedEvents(ev2, ParadoxDefinitionSearch.selector(project, eventFile)))

        // resolveInvokerEvents
        val invokersOf2 = ParadoxEventService.resolveInvokerEvents(ev2, ParadoxDefinitionSearch.selector(project, eventFile))
        assertEquals(listOf("test_ns.1"), invokersOf2.mapNotNull { it.definitionInfo?.name })
        val invokersOf3 = ParadoxEventService.resolveInvokerEvents(ev3, ParadoxDefinitionSearch.selector(project, eventFile))
        assertEquals(listOf("test_ns.1"), invokersOf3.mapNotNull { it.definitionInfo?.name })
        val invokersOf1 = ParadoxEventService.resolveInvokerEvents(ev1, ParadoxDefinitionSearch.selector(project, eventFile))
        assertEquals(emptyList<Any>(), invokersOf1)
    }

    // endregion

    // region Namespace, Type, Scope & Attributes

    @Test
    fun eventMetadata_validatesNamespacesAndInfersTypesScopesAndAttributes() {
        markFileInfo(gameType, "events/01_meta.txt")
        val eventFile = myFixture.configureByText(
            "01_meta.txt",
            """
            namespace = test_ns
            country_event = {
                id = test_ns.10
                is_triggered_only = yes
                hide_window = yes
            }
            planet_event = {
                id = test_ns.20
            }
            event = {
                id = test_ns.30
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = eventFile.block!!.propertyList

        val countryInfo = props[1].definitionInfo!!
        val planetInfo = props[2].definitionInfo!!
        val scopelessInfo = props[3].definitionInfo!!

        assertEquals("country", ParadoxEventManager.getType(countryInfo))
        assertEquals("country", ParadoxEventManager.getScope(countryInfo))
        assertEquals(setOf("triggered", "hidden"), ParadoxEventManager.getAttributes(countryInfo))

        assertEquals("planet", ParadoxEventManager.getType(planetInfo))
        assertEquals("planet", ParadoxEventManager.getScope(planetInfo))
        assertEquals(emptySet<String>(), ParadoxEventManager.getAttributes(planetInfo))

        assertEquals("scopeless", ParadoxEventManager.getType(scopelessInfo))
        assertEquals("any", ParadoxEventManager.getScope(scopelessInfo))

        assertTrue(ParadoxEventManager.isValidEventNamespace("test_ns"))
        assertFalse(ParadoxEventManager.isValidEventNamespace("bad-ns"))
        assertTrue(ParadoxEventManager.isValidEventId("test_ns.10"))
        assertFalse(ParadoxEventManager.isValidEventId("test_ns.abc"))
        assertTrue(ParadoxEventManager.isMatchedEventId("test_ns.10", "test_ns"))
        assertFalse(ParadoxEventManager.isMatchedEventId("other_ns.10", "test_ns"))
    }

    // endregion
}
