package icu.windea.pls.core.accessor

import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.reflect.KClass

/**
 * 补充 [AccessorTest] 未覆盖的访问器容错、类型不匹配与委托运算符边界。
 *
 * @see PropertyAccessor
 * @see MemberPropertyAccessor
 * @see StaticPropertyAccessor
 * @see FunctionAccessor
 * @see MemberFunctionAccessor
 * @see StaticFunctionAccessor
 * @see AccessorProviderImpl
 */
@RunWith(JUnit4::class)
class AccessorEdgeCasesTest {
    private val obj = AccessorObject("Windea", "Female", 24)

    // region Unsupported Access

    @Test
    fun property_get_unknownNameThrowsUnsupportedAccessorException() {
        Assert.assertThrows(UnsupportedAccessorException::class.java) {
            AccessorBuilder.property<_, String>(obj, "unknown", AccessorObject::class).get()
        }
    }

    @Test
    fun property_set_unknownNameThrowsUnsupportedAccessorException() {
        Assert.assertThrows(UnsupportedAccessorException::class.java) {
            AccessorBuilder.property<_, String>(obj, "unknown", AccessorObject::class).set("value")
        }
    }

    @Test
    fun staticProperty_get_instanceMemberNameThrowsUnsupportedAccessorException() {
        Assert.assertThrows(UnsupportedAccessorException::class.java) {
            AccessorBuilder.staticProperty<_, String>("introduce", AccessorObject::class).get()
        }
    }

    @Test
    fun function_call_argumentTypeMismatchThrowsUnsupportedAccessorException() {
        Assert.assertThrows(UnsupportedAccessorException::class.java) {
            AccessorBuilder.function(obj, "hello", AccessorObject::class).call(42)
        }
    }

    @Test
    fun function_call_argumentCountMismatchThrowsUnsupportedAccessorException() {
        Assert.assertThrows(UnsupportedAccessorException::class.java) {
            AccessorBuilder.function(obj, "hello", AccessorObject::class).call()
        }
    }

    // endregion

    // region Type Mismatch

    @Test
    @Suppress("UNCHECKED_CAST")
    fun provider_get_mismatchedTargetInstanceThrowsClassCastException() {
        val provider = AccessorProviderImpl(AccessorObject::class as KClass<Any>)
        Assert.assertThrows(ClassCastException::class.java) {
            provider.get<String>(Any(), "name")
        }
    }

    @Test
    @Suppress("UNCHECKED_CAST")
    fun provider_invoke_mismatchedTargetInstanceThrowsClassCastException() {
        val provider = AccessorProviderImpl(AccessorObject::class as KClass<Any>)
        Assert.assertThrows(ClassCastException::class.java) {
            provider.invoke(Any(), "helloWorld")
        }
    }

    // endregion

    // region Runtime Target Class Inference

    @Test
    fun memberProperty_withoutTargetClassName_infersTargetClassFromFirstInstance() {
        val targetClassName: String? = null
        val accessor = AccessorBuilder.memberProperty<String>("name", targetClassName)
        Assert.assertEquals("Windea", accessor.get(obj))
    }

    @Test
    fun memberFunction_withoutTargetClassName_infersTargetClassFromFirstInstance() {
        val targetClassName: String? = null
        val accessor = AccessorBuilder.memberFunction("helloWorld", targetClassName)
        Assert.assertEquals("hello world", accessor.call(obj))
    }

    // endregion

    // region Delegate Operators

    @Test
    fun memberProperty_delegateOperatorsReadAndWriteThroughAccessor() {
        val accessor = AccessorBuilder.memberProperty<AccessorObject, String>("introduce", AccessorObject::class)
        accessor.setValue(obj, AccessorObject::introduce, "delegated")
        Assert.assertEquals("delegated", obj.introduce)
        Assert.assertEquals("delegated", accessor.getValue(obj, AccessorObject::introduce))
    }

    @Test
    fun staticProperty_delegateOperatorsReadAndWriteThroughAccessor() {
        val accessor = AccessorBuilder.staticProperty<AccessorObject, String>("information", AccessorObject::class)
        val original = AccessorObject.information
        try {
            accessor.setValue(null, AccessorObject.Companion::information, "delegated static")
            Assert.assertEquals("delegated static", AccessorObject.information)
            Assert.assertEquals("delegated static", accessor.getValue(null, AccessorObject.Companion::information))
        } finally {
            AccessorObject.information = original
        }
    }

    @Test
    fun functionAccessors_invokeOperatorDelegatesToCall() {
        Assert.assertEquals("hello world", AccessorBuilder.function(obj, "helloWorld", AccessorObject::class)())
        Assert.assertEquals("hello world", AccessorBuilder.memberFunction("helloWorld", AccessorObject::class)(obj))
        Assert.assertEquals("greetings!", AccessorBuilder.staticFunction("greetings", AccessorObject::class)())
    }

    // endregion

    // region execute / executeOnly Error Suppression

    @Test
    fun function_execute_returnsResultOnSuccess() {
        Assert.assertEquals("hello world", AccessorBuilder.function(obj, "helloWorld", AccessorObject::class).execute<String>())
    }

    @Test
    fun function_execute_returnsNullInsteadOfThrowingOnFailure() {
        val accessor = AccessorBuilder.function(obj, "missingFunction", AccessorObject::class)
        Assert.assertNull(accessor.execute<String>())
        // Failures are reported only once per function name, subsequent failures remain suppressed as well.
        Assert.assertNull(accessor.execute<String>())
    }

    @Test
    fun function_executeOnly_doesNotThrowOnFailure() {
        val accessor = AccessorBuilder.function(obj, "missingFunction", AccessorObject::class)
        accessor.executeOnly()
        Assert.assertNull(accessor.execute<String>())
    }

    @Test
    fun memberFunction_execute_suppressesFailure() {
        val accessor = AccessorBuilder.memberFunction("missingFunction", AccessorObject::class)
        Assert.assertNull(accessor.execute<String>(obj))
        accessor.executeOnly(obj)
    }

    @Test
    fun staticFunction_execute_suppressesFailureForNonStaticFunction() {
        val accessor = AccessorBuilder.staticFunction("doInitialize", AccessorObject::class)
        Assert.assertNull(accessor.execute<String>())
        accessor.executeOnly()
    }

    @Test
    fun staticFunction_execute_returnsResultOnSuccess() {
        Assert.assertEquals("greetings!", AccessorBuilder.staticFunction("greetings", AccessorObject::class).execute<String>())
    }

    // endregion
}
