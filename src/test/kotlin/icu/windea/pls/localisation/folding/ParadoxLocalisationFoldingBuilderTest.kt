package icu.windea.pls.localisation.folding

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationFoldingBuilder
 * @see ChronicleSettings
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationFoldingBuilderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testCommentFolding_expand_true_whenNotCollapsedByDefault() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevComments = folding.comments
        val prevCommentsByDefault = folding.commentsByDefault
        try {
            folding.comments = true
            folding.commentsByDefault = false
            myFixture.testFoldingWithCollapseStatus("$testDataPath/localisation/folding/folding_comment_expand_true.test.yml")
        } finally {
            folding.comments = prevComments
            folding.commentsByDefault = prevCommentsByDefault
        }
    }

    @Test
    fun testCommentFolding_expand_false_whenCollapsedByDefault() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevComments = folding.comments
        val prevCommentsByDefault = folding.commentsByDefault
        try {
            folding.comments = true
            folding.commentsByDefault = true
            myFixture.testFoldingWithCollapseStatus("$testDataPath/localisation/folding/folding_comment_expand_false.test.yml")
        } finally {
            folding.comments = prevComments
            folding.commentsByDefault = prevCommentsByDefault
        }
    }

    @Test
    fun testConceptCommandFolding_withoutText() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevConceptCommands = folding.localisationConceptCommands
        val prevConceptCommandsByDefault = folding.localisationConceptCommandsByDefault
        val prevConceptStrings = folding.localisationConceptStrings
        try {
            folding.localisationConceptCommands = true
            folding.localisationConceptCommandsByDefault = false
            folding.localisationConceptStrings = false
            myFixture.configureByText(
                "test.yml",
                """
                l_english:
                 KEY:0 "Hello ['concept_foo']"
                """.trimIndent()
            )
            val builder = ParadoxLocalisationFoldingBuilder()
            val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            Assert.assertEquals(1, descriptors.size)
            val descriptor = descriptors.single()
            Assert.assertEquals("['concept_foo']", descriptor.element.text)
            Assert.assertEquals("['...']", builder.getPlaceholderText(descriptor.element, descriptor.range))
            Assert.assertEquals(false, builder.isCollapsedByDefault(descriptor.element))
        } finally {
            folding.localisationConceptCommands = prevConceptCommands
            folding.localisationConceptCommandsByDefault = prevConceptCommandsByDefault
            folding.localisationConceptStrings = prevConceptStrings
        }
    }

    @Test
    fun testConceptCommandFolding_withText() {
        val folding = ChronicleSettings.getInstance().state.folding
        val prevConceptCommands = folding.localisationConceptCommands
        val prevConceptCommandsByDefault = folding.localisationConceptCommandsByDefault
        val prevConceptStrings = folding.localisationConceptStrings
        try {
            folding.localisationConceptCommands = true
            folding.localisationConceptCommandsByDefault = true
            folding.localisationConceptStrings = false
            myFixture.configureByText(
                "test.yml",
                """
                l_english:
                 KEY:0 "Hello ['concept_foo', Custom Text]"
                """.trimIndent()
            )
            val builder = ParadoxLocalisationFoldingBuilder()
            val descriptors = builder.buildFoldRegions(myFixture.file, myFixture.editor.document, false)
            Assert.assertEquals(1, descriptors.size)
            val descriptor = descriptors.single()
            Assert.assertEquals("['concept_foo', Custom Text]", descriptor.element.text)
            Assert.assertEquals("['...', ...]", builder.getPlaceholderText(descriptor.element, descriptor.range))
            Assert.assertEquals(true, builder.isCollapsedByDefault(descriptor.element))
        } finally {
            folding.localisationConceptCommands = prevConceptCommands
            folding.localisationConceptCommandsByDefault = prevConceptCommandsByDefault
            folding.localisationConceptStrings = prevConceptStrings
        }
    }
}
