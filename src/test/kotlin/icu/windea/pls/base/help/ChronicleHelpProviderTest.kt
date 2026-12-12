package icu.windea.pls.base.help

import icu.windea.pls.model.constants.ChronicleUrls
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

/**
 * @see ChronicleHelpProvider
 * @see ChronicleHelpTopics
 */
@RunWith(Enclosed::class)
class ChronicleHelpProviderTest {
    @RunWith(Parameterized::class)
    class KnownTopicsTest(
        private val topicId: String,
        private val expectedSuffix: String,
    ) {
        private val provider = ChronicleHelpProvider()

        @Test
        fun getHelpPageUrl_resolvesExpectedRefDoc() {
            Assert.assertEquals(ChronicleUrls.refDoc(expectedSuffix), provider.getHelpPageUrl(topicId))
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0} -> {1}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf(ChronicleHelpTopics.configSettings, "config.html#settings-page"),
                arrayOf(ChronicleHelpTopics.integrationsSettings, "integrations.html#settings-page"),
                arrayOf(ChronicleHelpTopics.aiSettings, "ai.html#settings-page"),
                arrayOf(ChronicleHelpTopics.extensionsSettings, "extensions.html#settings-page"),
                arrayOf(ChronicleHelpTopics.diagramSettings, "extensions.html#diagram-settings-page"),
                arrayOf(ChronicleHelpTopics.diagramEventTree, "extensions.html#diagram-event-tree"),
                arrayOf(ChronicleHelpTopics.diagramTechTree, "extensions.html#diagram-tech-tree"),
            )
        }
    }

    @RunWith(JUnit4::class)
    class UnknownTopicTest {
        private val provider = ChronicleHelpProvider()

        @Test
        fun getHelpPageUrl_unknownOrEmpty_returnsNull() {
            Assert.assertNull(provider.getHelpPageUrl("chronicle.help.unknown"))
            Assert.assertNull(provider.getHelpPageUrl(""))
        }
    }
}
