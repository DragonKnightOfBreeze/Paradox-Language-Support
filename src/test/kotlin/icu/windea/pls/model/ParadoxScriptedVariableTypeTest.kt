package icu.windea.pls.model

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableType
 */
@RunWith(Enclosed::class)
class ParadoxScriptedVariableTypeTest {
    class UnitTests {
        @Test
        fun resolve_fromPath() {
            Assert.assertNull(ParadoxScriptedVariableType.resolve(null as ParadoxPath?))
            Assert.assertEquals(
                ParadoxScriptedVariableType.Global,
                ParadoxScriptedVariableType.resolve(ParadoxPath.resolve("common/scripted_variables/00_vars.txt")),
            )
            Assert.assertEquals(
                ParadoxScriptedVariableType.Local,
                ParadoxScriptedVariableType.resolve(ParadoxPath.resolve("common/traits/00_traits.txt")),
            )
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase(), ChronicleTestScope {
        @Before
        fun doSetUp() = markIntegrationTest()

        @After
        fun doTearDown() = clearIntegrationTest()

        @Test
        fun resolve_fromVirtualFileAndPsiFile() {
            markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
            myFixture.configureByText("00_vars.txt", "@v = 1")
            val psiFile = myFixture.file
            Assert.assertEquals(ParadoxScriptedVariableType.Global, ParadoxScriptedVariableType.resolve(psiFile))
            Assert.assertEquals(ParadoxScriptedVariableType.Global, ParadoxScriptedVariableType.resolve(psiFile.virtualFile))
        }
    }
}
