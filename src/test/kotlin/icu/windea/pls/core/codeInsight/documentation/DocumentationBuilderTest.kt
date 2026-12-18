package icu.windea.pls.core.codeInsight.documentation

import com.intellij.lang.documentation.DocumentationMarkup.CONTENT_END
import com.intellij.lang.documentation.DocumentationMarkup.CONTENT_START
import com.intellij.lang.documentation.DocumentationMarkup.DEFINITION_END
import com.intellij.lang.documentation.DocumentationMarkup.DEFINITION_START
import com.intellij.lang.documentation.DocumentationMarkup.GRAYED_END
import com.intellij.lang.documentation.DocumentationMarkup.GRAYED_START
import com.intellij.lang.documentation.DocumentationMarkup.SECTIONS_END
import com.intellij.lang.documentation.DocumentationMarkup.SECTIONS_START
import com.intellij.lang.documentation.DocumentationMarkup.SECTION_END
import com.intellij.lang.documentation.DocumentationMarkup.SECTION_HEADER_START
import com.intellij.lang.documentation.DocumentationMarkup.SECTION_SEPARATOR
import icu.windea.pls.core.toFileUrl
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 纯文本/HTML 拼接测试。不依赖平台夹具，仅验证生成的标记文本。
 *
 * @see DocumentationBuilder
 * @see buildDocumentation
 */
@RunWith(JUnit4::class)
class DocumentationBuilderTest {
    // region Construction & Append

    @Test
    fun buildDocumentation_defaultHintIsTrue() {
        Assert.assertTrue(buildDocumentation().hint)
    }

    @Test
    fun buildDocumentation_customHint() {
        Assert.assertFalse(buildDocumentation(hint = false).hint)
    }

    @Test
    fun buildDocumentation_blockInitializerIsApplied() {
        val builder = buildDocumentation { append("hello") }
        Assert.assertEquals("hello", builder.toString())
    }

    @Test
    fun append_stringAndAnyConcatenate() {
        val builder = buildDocumentation()
        builder.append("a").append(42).append(3.5)
        Assert.assertEquals("a423.5", builder.toString())
    }

    @Test
    fun isEmpty_reflectsContent() {
        val builder = buildDocumentation()
        Assert.assertTrue(builder.isEmpty())
        builder.append("x")
        Assert.assertFalse(builder.isEmpty())
    }

    @Test
    fun indent_appendsNonBreakingSpaces() {
        val builder = buildDocumentation()
        builder.indent()
        Assert.assertEquals("&nbsp;&nbsp;&nbsp;&nbsp;", builder.toString())
    }

    @Test
    fun br_appendsLineBreakTag() {
        val builder = buildDocumentation()
        builder.br()
        Assert.assertEquals("<br/>", builder.toString())
    }

    // endregion

    // region Link

    @Test
    fun link_escapesLabelByDefault() {
        val builder = buildDocumentation()
        builder.link("http://example.com", "<a&b>")
        Assert.assertEquals("<a href=\"http://example.com\">&lt;a&amp;b&gt;</a>", builder.toString())
    }

    @Test
    fun link_keepsRawLabelWhenEscapingDisabled() {
        val builder = buildDocumentation()
        builder.link("u", "<label>", escapeLabel = false)
        Assert.assertEquals("<a href=\"u\"><label></a>", builder.toString())
    }

    // endregion

    // region Image

    @Test
    fun image_externalUrlIsUsedAsIs() {
        val builder = buildDocumentation()
        builder.image("http://example.com/icon.png", local = false)
        Assert.assertEquals("<img src=\"http://example.com/icon.png\"/>", builder.toString())
    }

    @Test
    fun image_textIconMarkerIsAdded() {
        val builder = buildDocumentation()
        builder.image("http://example.com/icon.png", local = false, textIcon = true)
        Assert.assertEquals("<img src=\"http://example.com/icon.png\" data-text-icon=\"true\"/>", builder.toString())
    }

    @Test
    fun image_sizedExternalImageIncludesDimensions() {
        val builder = buildDocumentation()
        builder.image("http://example.com/icon.png", width = 10, height = 20, local = false)
        Assert.assertEquals(
            "<img src=\"http://example.com/icon.png\" width=\"10\" height=\"20\" vspace=\"0\" hspace=\"0\"/>",
            builder.toString(),
        )
    }

    @Test
    fun removeImage_deletesLocalImageTag() {
        val url = "icon.png"
        val builder = buildDocumentation()
        builder.append("a").image(url).append("b")
        builder.removeImage(url)
        Assert.assertEquals("ab", builder.toString())
    }

    @Test
    fun replaceImage_rewritesToNewLocalUrl() {
        val url = "old.png"
        val newUrl = "new.png"
        val builder = buildDocumentation()
        builder.image(url)
        builder.replaceImage(url, newUrl)
        Assert.assertEquals("<img src=\"${newUrl.toFileUrl()}\"/>", builder.toString())
    }

    @Test
    fun resizeImage_resizesTextIconTag() {
        val url = "icon.png"
        val builder = buildDocumentation()
        builder.image(url, textIcon = true)
        builder.resizeImage(url, width = 32, height = 16)
        Assert.assertEquals(
            "<img src=\"${url.toFileUrl()}\" width=\"32\" height=\"16\" vspace=\"0\" hspace=\"0\"/>",
            builder.toString(),
        )
    }

    @Test
    fun resizeImage_doesNotAffectPlainImageTag() {
        val url = "plain.png"
        val builder = buildDocumentation()
        builder.image(url)
        builder.resizeImage(url, width = 32, height = 16)
        Assert.assertEquals("<img src=\"${url.toFileUrl()}\"/>", builder.toString())
    }

    @Test
    fun clearTextIconMarkers_removesMarkerAttribute() {
        val url = "icon.png"
        val builder = buildDocumentation()
        builder.image(url, textIcon = true)
        builder.clearTextIconMarkers()
        Assert.assertEquals("<img src=\"${url.toFileUrl()}\"/>", builder.toString())
    }

    // endregion

    // region Blocks & Sections

    @Test
    fun definition_wrapsContentInDefinitionMarkup() {
        val builder = buildDocumentation()
        builder.definition { append("d") }
        Assert.assertEquals(DEFINITION_START + "d" + DEFINITION_END, builder.toString())
    }

    @Test
    fun content_wrapsContentInContentMarkup() {
        val builder = buildDocumentation()
        builder.content { append("c") }
        Assert.assertEquals(CONTENT_START + "c" + CONTENT_END, builder.toString())
    }

    @Test
    fun grayed_wrapsContentInGrayedMarkup() {
        val builder = buildDocumentation()
        builder.grayed { append("g") }
        Assert.assertEquals(GRAYED_START + "g" + GRAYED_END, builder.toString())
    }

    @Test
    fun section_formatsHeaderAndValue() {
        val builder = buildDocumentation()
        builder.section("Title", "Value")
        val expected = SECTION_HEADER_START + "Title: " + SECTION_SEPARATOR + "<p>Value" + SECTION_END
        Assert.assertEquals(expected, builder.toString())
    }

    @Test
    fun buildSections_noSectionsIsNoOp() {
        val builder = buildDocumentation()
        builder.buildSections()
        Assert.assertEquals("", builder.toString())
    }

    @Test
    fun buildSections_rendersGroupedSectionsInIndexOrder() {
        val builder = buildDocumentation()
        builder.getSections(0)["A"] = "1"
        builder.getSections(1)["B"] = "2"
        builder.buildSections()
        val text = builder.toString()
        Assert.assertTrue(text.startsWith(SECTIONS_START))
        Assert.assertTrue(text.endsWith(SECTIONS_END))
        Assert.assertTrue(SECTION_HEADER_START + "A: " in text)
        Assert.assertTrue(SECTION_HEADER_START + "B: " in text)
        Assert.assertTrue(text.indexOf("A: ") < text.indexOf("B: "))
    }

    // endregion

    // region Registration

    @Test
    fun registerImages_returnsSameBuilder() {
        val builder = buildDocumentation()
        Assert.assertSame(builder, builder.registerImages(emptyMap()))
    }

    @Test
    fun registerExternalUrl_returnsSameBuilder() {
        val builder = buildDocumentation()
        Assert.assertSame(builder, builder.registerExternalUrl("http://example.com"))
    }

    // endregion
}
