package icu.windea.pls.base.help

import icu.windea.pls.model.constants.ChronicleUrls
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

/**
 * @see ChronicleHelpProvider
 * @see ChronicleHelpTopics
 */
class ChronicleHelpProviderTest {
    private val provider = ChronicleHelpProvider()

    @Test
    fun getHelpPageUrl_resolvesExpectedRefDoc() {
        val cases = listOf(
            ChronicleHelpTopics.configSettings to "config.html#settings-page",
            ChronicleHelpTopics.integrationsSettings to "integrations.html#settings-page",
            ChronicleHelpTopics.aiSettings to "ai.html#settings-page",
            ChronicleHelpTopics.extensionsSettings to "extensions.html#settings-page",
            ChronicleHelpTopics.diagramSettings to "extensions.html#diagram-settings-page",
            ChronicleHelpTopics.diagramEventTree to "extensions.html#diagram-event-tree",
            ChronicleHelpTopics.diagramTechTree to "extensions.html#diagram-tech-tree",
        )
        collectMatrixFailures("Known help topics matrix") {
            for ((topicId, expectedSuffix) in cases) {
                runCase("$topicId -> $expectedSuffix") {
                    Assert.assertEquals(ChronicleUrls.refDoc(expectedSuffix), provider.getHelpPageUrl(topicId))
                }
            }
        }
    }

    @Test
    fun getHelpPageUrl_unknownOrEmpty_returnsNull() {
        Assert.assertNull(provider.getHelpPageUrl("chronicle.help.unknown"))
        Assert.assertNull(provider.getHelpPageUrl(""))
    }
}
