package icu.windea.pls.lang.actions

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtOption
import icu.windea.pls.cwt.psi.CwtProperty
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtQualifiedNameProvider
 */
@RunWith(JUnit4::class)
class CwtQualifiedNameProviderTest : BasePlatformTestCase() {
    private val provider = CwtQualifiedNameProvider()

    @Test
    fun testPropertyAndOptionAndUnsupportedElements() {
        val cwtFile = myFixture.configureByText(
            "qn.test.cwt",
            """
            ## severity = warning
            my_rule = scalar
            """.trimIndent()
        ) as CwtFile
        val option = PsiTreeUtil.findChildOfType(cwtFile.block!!, CwtOption::class.java)!!
        val property = PsiTreeUtil.findChildOfType(cwtFile.block!!, CwtProperty::class.java)!!

        Assert.assertEquals(option, provider.adjustElementToCopy(option.optionKey))
        Assert.assertEquals("severity", provider.getQualifiedName(option))

        Assert.assertEquals(property, provider.adjustElementToCopy(property.propertyKey))
        Assert.assertEquals("my_rule", provider.getQualifiedName(property))

        Assert.assertNull(provider.adjustElementToCopy(cwtFile))
        Assert.assertNull(provider.getQualifiedName(cwtFile))
        Assert.assertNull(provider.qualifiedNameToElement("my_rule", project))
    }
}
