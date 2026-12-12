package icu.windea.pls.test.issues

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.values.LazyValue
import icu.windea.pls.ep.resolve.config.CwtRelatedConfigProvider
import icu.windea.pls.test.ChronicleTestScope
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * See: [#459](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/459)
 *
 * Various EP interfaces eagerly computed their `LazyValue` caches inside the companion object
 * `init { ... }` block. That block runs during `<clinit>`, so reading `EP_NAME.extensionList` while
 * a read action was unavailable or the thread was canceled (`ReadAction.CannotReadException` /
 * `ProcessCanceledException`) made the class initialization fail permanently with
 * `ExceptionInInitializerError`, because `<clinit>` is only attempted once per class.
 *
 * Cause: `CACHE.initialize { ... }` / `CACHE.reinitialize { ... }` was invoked eagerly from `init`,
 * instead of lazily from the cache read entry point.
 *
 * Solution: `init { ... }` only registers `EP_NAME.addExtensionPointListener { ... }`; the first cache
 * read calls `CACHE.initialize { ... }`. A throwing (e.g. canceled) initializer never marks the value
 * as initialized, so a later retry can complete normally and the class load never executes EP reads.
 *
 * see:
 * - `src/main/kotlin/icu/windea/pls/ep/resolve/config/CwtRelatedConfigProvider.kt`
 * - `src/main/kotlin/icu/windea/pls/core/util/values/LazyValue.kt`
 *
 * @see LazyValue
 * @see CwtRelatedConfigProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue459Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    // region LazyValue

    @Test
    fun testLazyValue_doesNotMarkInitializedWhenInitializerCanceled() {
        val lazyValue = LazyValue<String>()

        Assert.assertThrows(ProcessCanceledException::class.java) {
            lazyValue.initialize { throw ProcessCanceledException() }
        }

        // A failed (e.g. canceled) initialization must not poison the value.
        Assert.assertFalse(lazyValue.isInitialized())
        Assert.assertNull(lazyValue.getOrNull())

        // Retrying after cancellation must run the initializer again and succeed.
        Assert.assertEquals("recovered", lazyValue.initialize { "recovered" })
        Assert.assertTrue(lazyValue.isInitialized())
        Assert.assertEquals("recovered", lazyValue.get())
        Assert.assertEquals("recovered", lazyValue.getOrNull())
    }

    // endregion

    // region EP cache

    @Test
    fun testEpCache_isInitializedLazily() {
        // `<clinit>` is only attempted once per JVM, and other tests in the same fork may already
        // have loaded the target first (e.g. `GotoRelatedConfigsHandlerTest` initializes the cache
        // via `ParadoxConfigService`). Reload the interface and its companion in an isolated loader
        // so the initial `<clinit>` can be observed deterministically regardless of test order.
        val targetName = CwtRelatedConfigProvider::class.java.name
        val companionName = "$targetName\$INSTANCE"
        val loader = IsolatedClassLoader(javaClass.classLoader, setOf(targetName, companionName))
        val targetClass = Class.forName(targetName, true, loader)

        // The cache must still be uninitialized after `<clinit>`; otherwise it was eagerly computed from `init { ... }`.
        val cache = targetClass.getField("CACHE").get(null) as LazyValue<*>
        Assert.assertFalse("EP cache must not be computed during <clinit>", cache.isInitialized())

        // The first query lazily initializes the cache.
        val companion = targetClass.getField("INSTANCE").get(null)!!
        val providers = companion.javaClass.getMethod("getAll").invoke(companion) as List<*>
        Assert.assertTrue(cache.isInitialized())
        Assert.assertFalse("Expected registered related config providers", providers.isEmpty())
    }

    // endregion

    /**
     * 仅对指定的一组类采用“父加载器优先”以外的子优先加载，使其 `<clinit>`（及伴生对象构造）可在测试中重新执行一次。
     * 其余类型（平台类、插件工具类等）仍委托父加载器，从而复用真实的扩展点与 `LazyValue`。
     */
    private class IsolatedClassLoader(
        parent: ClassLoader,
        private val childFirstClassNames: Set<String>,
    ) : ClassLoader(parent) {
        override fun loadClass(name: String, resolve: Boolean): Class<*> {
            if (name !in childFirstClassNames) return super.loadClass(name, resolve)
            synchronized(getClassLoadingLock(name)) {
                findLoadedClass(name)?.let { return it }
                val bytes = this.parent!!.getResourceAsStream(name.replace('.', '/') + ".class")?.use { it.readBytes() }
                    ?: throw ClassNotFoundException(name)
                val clazz = defineClass(name, bytes, 0, bytes.size)
                if (resolve) resolveClass(clazz)
                return clazz
            }
        }
    }
}
