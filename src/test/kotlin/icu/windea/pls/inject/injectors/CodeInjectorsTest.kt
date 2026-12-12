package icu.windea.pls.inject.injectors

import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.testFramework.ExtensionTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.inject.CodeInjector
import icu.windea.pls.inject.CodeInjectorBase
import icu.windea.pls.inject.CodeInjectorContext
import icu.windea.pls.inject.annotations.FieldCache
import icu.windea.pls.inject.annotations.InjectMethod
import icu.windea.pls.inject.annotations.InjectReturnValue
import icu.windea.pls.inject.annotations.InjectionTarget
import icu.windea.pls.inject.annotations.OptimizedField
import icu.windea.pls.inject.injectors.fix.IdentifierHighlightingComputerCodeInjector
import icu.windea.pls.inject.injectors.fix.InjectLanguageActionCodeInjector
import icu.windea.pls.inject.injectors.fix.SymbolNavigationServiceImplCodeInjector
import icu.windea.pls.inject.injectors.fix.WithAttributesPresentationCodeInjector
import icu.windea.pls.inject.supports.BaseCodeInjectorSupport
import icu.windea.pls.inject.supports.FieldCacheCodeInjectorSupport
import icu.windea.pls.inject.supports.OptimizedFieldCodeInjectorSupport
import javassist.ClassClassPath
import javassist.CtClass
import javassist.CtNewConstructor
import javassist.CtNewMethod
import org.junit.After
import org.junit.Assert
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicReference

/**
 * @see CodeInjector
 * @see CodeInjectorBase
 * @see CodeInjectorContext
 * @see BaseCodeInjectorSupport
 * @see FieldCacheCodeInjectorSupport
 * @see OptimizedFieldCodeInjectorSupport
 */
@Suppress("unused")
@RunWith(JUnit4::class)
class CodeInjectorsTest : BasePlatformTestCase() {
    private companion object {
        // NOTE: Annotation arguments must be compile-time constants.
        // Also note that nested classes use '$' in JVM internal names.
        const val TARGET_BEFORE = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetBefore"
        const val TARGET_BODY = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetBody"
        const val TARGET_AFTER = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetAfter"
        const val TARGET_AFTER_FINALLY = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetAfterFinally"
        const val TARGET_STATIC = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetStatic"
        const val TARGET_PARTIAL_ARGS = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetPartialArgs"
        const val TARGET_PLUGIN_ID_SKIP = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$TargetPluginIdSkip"
        const val TARGET_INTERNAL_TO_STRING_MODEL = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$InternalToStringModel"
        const val TARGET_FIELD_CACHE_MODEL = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$FieldCacheModel"
        const val TARGET_OPTIMIZED_FIELD_MODEL = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$OptimizedFieldModel"
        const val TARGET_RECEIVER = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$ExtensionReceiverModel"
        const val TARGET_FIELD_CACHE_NO_CLEANUP = "icu.windea.pls.inject.injectors.CodeInjectorsTest\$FieldCacheNoCleanupModel"
    }

    private class InternalToStringModel(private val v: Int) {
        override fun toString(): String = "V:$v"
    }

    private class FieldCacheModel {
        private var computeCount: Int = 0

        fun compute(): Int {
            computeCount++
            return computeCount
        }

        fun cleanUp() {
        }

        fun getComputeCount(): Int = computeCount
    }

    private class FieldCacheNoCleanupModel {
        private var computeCount: Int = 0

        fun compute(): Int {
            computeCount++
            return computeCount
        }

        fun getComputeCount(): Int = computeCount
    }

    private class TestCodeInjector(
        override val id: String,
        private val body: () -> Unit,
    ) : UserDataHolderBase(), CodeInjector {
        override fun inject() = body()
    }

    private open class OptimizedFieldOldType {
        open fun kind(): String = "old"
    }

    private class OptimizedFieldNewType : OptimizedFieldOldType() {
        override fun kind(): String = "new"
    }

    private class OptimizedFieldModel {
        private var value: OptimizedFieldOldType = OptimizedFieldOldType()

        fun getKind(): String = value.kind()
    }

    @Before
    fun doSetUp() {
        // CodeInjectorBase uses CodeInjectorContext.classPool. We reset it per test to avoid cross-test pollution.
        // ClassClassPath(javaClass) ensures Javassist can resolve test classes created/used in this test.
        CodeInjectorContext.classPool = CodeInjectorContext.initClassPool().also { it.appendClassPath(ClassClassPath(javaClass)) }
        CodeInjectorContext.codeInjectors.clear()
    }

    @After
    fun doTearDown() {
        CodeInjectorContext.cleanUp()
    }

    private fun makeTargetClass(className: String, methods: List<String>): CtClass {
        val pool = CodeInjectorContext.classPool ?: error("ClassPool is not initialized")
        val ctClass = pool.makeClass(className)
        ctClass.addConstructor(CtNewConstructor.defaultConstructor(ctClass))
        methods.forEach { ctClass.addMethod(CtNewMethod.make(it, ctClass)) }
        // Prevent pruning so that CtClass is fully materialized for later transformations.
        ctClass.stopPruning(true)
        return ctClass
    }

    private fun findLoadedClass(classLoader: ClassLoader, className: String): Class<*>? {
        // We use reflection to check if the target class has already been loaded.
        // If it is already loaded, CtClass.toClass() will fail because classes cannot be defined twice.
        val m = ClassLoader::class.java.getDeclaredMethod("findLoadedClass", String::class.java)
        m.isAccessible = true
        return m.invoke(classLoader, className) as? Class<*>
    }

    private fun registerInjector(codeInjector: CodeInjector) {
        CodeInjectorContext.codeInjectors[codeInjector.id] = codeInjector
    }

    // region BaseCodeInjectorSupport Tests

    @Test
    fun baseSupport_before_continueInvocation_test() {
        // Build a target class dynamically so we don't touch any production/platform classes.
        makeTargetClass(
            TARGET_BEFORE,
            listOf(
                "public int sum(int a, int b) { return a + b; }"
            )
        )

        // pluginId is required here to force CodeInjectorBase to define the modified class in the plugin classloader.
        @InjectionTarget(TARGET_BEFORE, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sum", pointer = InjectMethod.Pointer.BEFORE)
            fun before(a: Int, b: Int): Int {
                if (a == 0) continueInvocation()
                return a * b
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_BEFORE, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val method = clazz.getMethod("sum", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        assertEquals(5, method.invoke(instance, 0, 5))
        assertEquals(6, method.invoke(instance, 2, 3))
    }

    @Test
    fun baseSupport_body_replace_test() {
        // Pointer.BODY replaces the whole method body (i.e., the original implementation is not executed).
        makeTargetClass(
            TARGET_BODY,
            listOf(
                "public int sum(int a, int b) { return a + b; }"
            )
        )

        @InjectionTarget(TARGET_BODY, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sum", pointer = InjectMethod.Pointer.BODY)
            fun sum(a: Int, b: Int): Int {
                return a - b
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_BODY, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val method = clazz.getMethod("sum", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        assertEquals(1, method.invoke(instance, 2, 1))
    }

    @Test
    fun baseSupport_after_useReturnValue_test() {
        // `Pointer.AFTER` runs after the original method body and can override the return value.
        // The original return value is passed to the injection method as an extra parameter.
        makeTargetClass(
            TARGET_AFTER,
            listOf(
                "public int sum(int a, int b) { return a + b; }"
            )
        )

        @InjectionTarget(TARGET_AFTER, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sum", pointer = InjectMethod.Pointer.AFTER)
            fun after(a: Int, b: Int, @InjectReturnValue returnValue: Int): Int {
                return returnValue + 1
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_AFTER, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val method = clazz.getMethod("sum", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        assertEquals(4, method.invoke(instance, 1, 2))
    }

    @Test
    fun baseSupport_afterFinally_useReturnValue_test() {
        // Pointer.AFTER_FINALLY is implemented via a try/finally-style pattern.
        // It also provides the original return value to the injection method.
        makeTargetClass(
            TARGET_AFTER_FINALLY,
            listOf(
                "public int sum(int a, int b) { return a + b; }"
            )
        )

        @InjectionTarget(TARGET_AFTER_FINALLY, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sum", pointer = InjectMethod.Pointer.AFTER_FINALLY)
            fun afterFinally(a: Int, b: Int, @InjectReturnValue returnValue: Int): Int {
                return returnValue + 2
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_AFTER_FINALLY, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val method = clazz.getMethod("sum", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        assertEquals(5, method.invoke(instance, 1, 2))
    }

    @Test
    fun baseSupport_staticMethod_test() {
        // Static target methods require static = true so that the generated call site uses a null receiver.
        makeTargetClass(
            TARGET_STATIC,
            listOf(
                "public static int sumStatic(int a, int b) { return a + b; }"
            )
        )

        @InjectionTarget(TARGET_STATIC, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sumStatic", pointer = InjectMethod.Pointer.BODY, static = true)
            fun sumStatic(a: Int, b: Int): Int {
                return a * b
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_STATIC, false, this::class.java.classLoader)
        val method = clazz.getMethod("sumStatic", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        assertEquals(6, method.invoke(null, 2, 3))
    }

    @Test
    fun baseSupport_body_partialArgs_test() {
        // Inject method can accept fewer normal parameters than target method (prefix matching).
        makeTargetClass(
            TARGET_PARTIAL_ARGS,
            listOf(
                "public int sum3(int a, int b, int c) { return a + b + c; }"
            )
        )

        @InjectionTarget(TARGET_PARTIAL_ARGS, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sum3", pointer = InjectMethod.Pointer.BODY)
            fun sum3(a: Int): Int {
                return a
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_PARTIAL_ARGS, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val method = clazz.getMethod(
            "sum3",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )
        assertEquals(1, method.invoke(instance, 1, 2, 3))
    }

    // endregion

    // region Plugin Scope, Field Cache & Optimized Field Tests

    @Test
    fun injector_pluginId_notEnabled_skip_test() {
        // If pluginId is specified but the plugin is not enabled, CodeInjectorBase.inject() will skip injection.
        // This test verifies that the target class is not defined/loaded as a side effect.
        makeTargetClass(
            TARGET_PLUGIN_ID_SKIP,
            listOf(
                "public int sum(int a, int b) { return a + b; }"
            )
        )

        assertNull(findLoadedClass(javaClass.classLoader, TARGET_PLUGIN_ID_SKIP))

        @InjectionTarget(TARGET_PLUGIN_ID_SKIP, pluginId = "__not_enabled_plugin_id__")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "sum", pointer = InjectMethod.Pointer.BODY)
            fun sum(a: Int, b: Int): Int {
                return a - b
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        assertNull(findLoadedClass(javaClass.classLoader, TARGET_PLUGIN_ID_SKIP))
    }

    @Test
    fun inject_internalModel_toString_after_test() {
        // Do NOT inject any production classes (platform or plugin) in tests.
        // Redefining a real class would globally change its behavior and may break unrelated tests.
        Assume.assumeTrue(
            "Target class already loaded; injection redefinition is only valid once per JVM",
            findLoadedClass(this::class.java.classLoader, TARGET_INTERNAL_TO_STRING_MODEL) == null,
        )

        @InjectionTarget(TARGET_INTERNAL_TO_STRING_MODEL)
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "toString", pointer = InjectMethod.Pointer.AFTER)
            fun after(@InjectReturnValue returnValue: Any?): String {
                return "X:" + (returnValue?.toString() ?: "null")
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_INTERNAL_TO_STRING_MODEL, false, this::class.java.classLoader)
        val ctor = clazz.getDeclaredConstructor(Int::class.javaPrimitiveType)
        val instance = ctor.newInstance(1)
        assertTrue(instance.toString().startsWith("X:"))
    }

    @Test
    fun fieldCache_support_cache_and_cleanup_test() {
        // FieldCacheCodeInjectorSupport injects a cache field and reuses it until cleanUp is called.
        Assume.assumeTrue(
            "Target class already loaded; injection redefinition is only valid once per JVM",
            findLoadedClass(this::class.java.classLoader, TARGET_FIELD_CACHE_MODEL) == null,
        )

        @InjectionTarget(TARGET_FIELD_CACHE_MODEL)
        @FieldCache("compute", cleanUp = "cleanUp")
        class Injector : CodeInjectorBase()

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_FIELD_CACHE_MODEL, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()

        val compute = clazz.getMethod("compute")
        val cleanUp = clazz.getMethod("cleanUp")
        val getComputeCount = clazz.getMethod("getComputeCount")

        assertEquals(1, compute.invoke(instance))
        assertEquals(1, compute.invoke(instance))
        assertEquals(1, getComputeCount.invoke(instance))

        cleanUp.invoke(instance)
        assertEquals(2, compute.invoke(instance))
        assertEquals(2, getComputeCount.invoke(instance))
    }

    @Test
    fun optimizedField_support_replaceType_and_init_test() {
        // OptimizedFieldCodeInjectorSupport can replace a field type and update its initialization logic.
        Assume.assumeTrue(
            "Target class already loaded; injection redefinition is only valid once per JVM",
            findLoadedClass(this::class.java.classLoader, TARGET_OPTIMIZED_FIELD_MODEL) == null,
        )

        @InjectionTarget(TARGET_OPTIMIZED_FIELD_MODEL)
        @OptimizedField(value = "value", type = OptimizedFieldNewType::class, initType = OptimizedFieldNewType::class)
        class Injector : CodeInjectorBase()

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_OPTIMIZED_FIELD_MODEL, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()

        val getKind = clazz.getMethod("getKind")
        assertEquals("new", getKind.invoke(instance))

        val field = clazz.getDeclaredField("value")
        assertEquals(OptimizedFieldNewType::class.java.name, field.type.name)
    }

    // endregion

    // region CodeInjectorContext Mechanism & Fix Injectors

    @Test
    fun baseSupport_extensionReceiver_bindsTargetToReceiver_test() {
        // The injected method is an extension function, so the target instance must be bound to the receiver.
        makeTargetClass(TARGET_RECEIVER, listOf("public int value() { return 41; }"))
        val capturedReceiver = AtomicReference<Any?>()

        @InjectionTarget(TARGET_RECEIVER, pluginId = "icu.windea.pls")
        class Injector : CodeInjectorBase() {
            @InjectMethod(value = "value", pointer = InjectMethod.Pointer.AFTER)
            fun Any.after(@InjectReturnValue returnValue: Int): Int {
                capturedReceiver.set(this)
                return returnValue + 1
            }
        }

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_RECEIVER, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val method = clazz.getMethod("value")
        assertEquals(42, method.invoke(instance))
        assertSame("Receiver must be bound to the injection target instance", instance, capturedReceiver.get())
    }

    @Test
    fun applyCodeInjectors_isolatesFailingInjectorAndKeepsApplying_test() {
        val failing = TestCodeInjector("ctx-fail-${System.nanoTime()}") { throw IllegalStateException("boom") }
        val succeeding = TestCodeInjector("ctx-ok-${System.nanoTime()}") {}
        ExtensionTestUtil.maskExtensions(CodeInjector.EP_NAME, listOf(failing, succeeding), testRootDisposable)

        CodeInjectorContext.applyCodeInjectors()

        assertTrue(failing.id in CodeInjectorContext.codeInjectors)
        assertTrue(succeeding.id in CodeInjectorContext.codeInjectors)
    }

    @Test
    fun applyCodeInjectors_propagatesCancellation_test() {
        val cancelling = TestCodeInjector("ctx-cancel-${System.nanoTime()}") { throw CancellationException("cancelled") }
        val succeeding = TestCodeInjector("ctx-after-cancel-${System.nanoTime()}") {}
        ExtensionTestUtil.maskExtensions(CodeInjector.EP_NAME, listOf(cancelling, succeeding), testRootDisposable)

        Assert.assertThrows(CancellationException::class.java) { CodeInjectorContext.applyCodeInjectors() }
        assertFalse(cancelling.id in CodeInjectorContext.codeInjectors)
        assertFalse(succeeding.id in CodeInjectorContext.codeInjectors)
    }

    @Test
    fun execute_wrapsEscapingExceptionAndReturnsNull_test() {
        val id = "ctx-exec-${System.nanoTime()}"
        assertNull(CodeInjectorContext.execute(id, "op") { throw IllegalStateException("boom") })
    }

    @Test
    fun execute_propagatesCancellation_test() {
        Assert.assertThrows(CancellationException::class.java) {
            CodeInjectorContext.execute("ctx-exec-cancel-${System.nanoTime()}", "op") { throw CancellationException("cancelled") }
        }
    }

    @Test
    fun reportError_deduplicatesSameInjectorAndName_test() {
        val before = CodeInjectorContext.reportedErrorCount()
        val id = "ctx-report-${System.nanoTime()}"

        CodeInjectorContext.reportError(id, "compute", IllegalStateException("first"))
        assertEquals(before + 1, CodeInjectorContext.reportedErrorCount())

        CodeInjectorContext.reportError(id, "compute", IllegalStateException("second"))
        assertEquals("Same injector and name must only be reported once", before + 1, CodeInjectorContext.reportedErrorCount())

        CodeInjectorContext.reportError(id, "other", IllegalStateException("third"))
        assertEquals(before + 2, CodeInjectorContext.reportedErrorCount())
    }

    @Test
    fun fieldCache_support_withoutCleanUp_reusesCacheIndefinitely_test() {
        Assume.assumeTrue(
            "Target class already loaded; injection redefinition is only valid once per JVM",
            findLoadedClass(this::class.java.classLoader, TARGET_FIELD_CACHE_NO_CLEANUP) == null,
        )

        @InjectionTarget(TARGET_FIELD_CACHE_NO_CLEANUP)
        @FieldCache("compute")
        class Injector : CodeInjectorBase()

        val injector = Injector()
        injector.inject()
        registerInjector(injector)

        val clazz = Class.forName(TARGET_FIELD_CACHE_NO_CLEANUP, false, this::class.java.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val compute = clazz.getMethod("compute")
        val getComputeCount = clazz.getMethod("getComputeCount")

        assertEquals(1, compute.invoke(instance))
        assertEquals(1, compute.invoke(instance))
        assertEquals(1, compute.invoke(instance))
        assertEquals(1, getComputeCount.invoke(instance))
    }

    @Test
    fun fixInjectors_declareInjectionTargetAndExtendBase_test() {
        val fixInjectorClasses = listOf(
            WithAttributesPresentationCodeInjector::class.java,
            IdentifierHighlightingComputerCodeInjector::class.java,
            SymbolNavigationServiceImplCodeInjector::class.java,
            InjectLanguageActionCodeInjector::class.java,
        )
        for (clazz in fixInjectorClasses) {
            val annotation = clazz.getAnnotation(InjectionTarget::class.java)
            assertNotNull("$clazz must be annotated with @InjectionTarget", annotation)
            assertTrue("$clazz target name must not be blank", annotation!!.value.isNotBlank())
            assertTrue("$clazz must extend CodeInjectorBase", CodeInjectorBase::class.java.isAssignableFrom(clazz))
        }
    }

    // endregion
}
