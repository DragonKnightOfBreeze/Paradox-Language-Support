package icu.windea.pls.integrations.translation

import com.intellij.testFramework.ExtensionTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see TranslationToolService
 */
@RunWith(JUnit4::class)
class TranslationToolServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun setUp() {
        super.setUp()
        markIntegrationTest()
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    override fun tearDown() {
        clearIntegrationTest()
        super.tearDown()
    }

    @Test
    fun findTool_selectsLastAvailableProvider() {
        val unavailable = fakeProvider("p1", available = false)
        val first = fakeProvider("p2", available = true)
        val last = fakeProvider("p3", available = true)
        ExtensionTestUtil.maskExtensions(TranslationToolProvider.EP_NAME, listOf(first, last, unavailable), testRootDisposable)

        Assert.assertSame(last, TranslationToolService.getInstance().findTool())
    }

    @Test
    fun translate_throwsUnsupportedWhenNoToolAvailable() {
        ExtensionTestUtil.maskExtensions(TranslationToolProvider.EP_NAME, emptyList(), testRootDisposable)
        val service = TranslationToolService.getInstance()

        Assert.assertThrows(UnsupportedOperationException::class.java) {
            runBlocking { service.translate("Hello", "en", "zh") }
        }
        val targetLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!
        Assert.assertThrows(UnsupportedOperationException::class.java) {
            runBlocking { service.translate("Hello", null, targetLocale) }
        }
    }

    @Test
    fun translate_delegatesToAvailableProvider() {
        val working = fakeProvider("ok", available = true, onTranslateString = { text, s, t -> "$text:$s->$t" }, onTranslateLocale = { text, _, t -> "$text@${t.name}" })
        ExtensionTestUtil.maskExtensions(TranslationToolProvider.EP_NAME, listOf(working), testRootDisposable)
        val service = TranslationToolService.getInstance()

        runBlocking {
            Assert.assertEquals("Hi:en->zh", service.translate("Hi", "en", "zh"))
            val targetLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!
            Assert.assertEquals("Hi@l_simp_chinese", service.translate("Hi", null, targetLocale))
        }
    }

    @Test
    fun translate_rethrowsProviderException() {
        val failing = fakeProvider("fail", available = true, onTranslateString = { _, _, _ -> throw IllegalStateException("boom") })
        ExtensionTestUtil.maskExtensions(TranslationToolProvider.EP_NAME, listOf(failing), testRootDisposable)

        val thrown = Assert.assertThrows(IllegalStateException::class.java) {
            runBlocking { TranslationToolService.getInstance().translate("Hi", "en", "zh") }
        }
        Assert.assertEquals("boom", thrown.message)
    }

    @Test
    fun translate_propagatesCancellation() {
        val cancelling = fakeProvider("cancel", available = true, onTranslateString = { _, _, _ -> throw CancellationException("cancelled") })
        ExtensionTestUtil.maskExtensions(TranslationToolProvider.EP_NAME, listOf(cancelling), testRootDisposable)

        Assert.assertThrows(CancellationException::class.java) {
            runBlocking { TranslationToolService.getInstance().translate("Hi", "en", "zh") }
        }
    }

    private fun fakeProvider(
        name: String,
        available: Boolean,
        onTranslateString: suspend (String, String?, String) -> String? = { t, _, _ -> t },
        onTranslateLocale: suspend (String, CwtLocaleConfig?, CwtLocaleConfig) -> String? = { t, _, _ -> t },
    ): TranslationToolProvider {
        return object : TranslationToolProvider {
            override val name: String = name
            override fun isAvailable(): Boolean = available
            override suspend fun translate(text: String, sourceLocale: String?, targetLocale: String): String? =
                onTranslateString(text, sourceLocale, targetLocale)

            override suspend fun translate(text: String, sourceLocale: CwtLocaleConfig?, targetLocale: CwtLocaleConfig): String? =
                onTranslateLocale(text, sourceLocale, targetLocale)
        }
    }
}
