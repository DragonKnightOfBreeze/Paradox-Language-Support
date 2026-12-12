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
 * @see ParadoxLocalisationType
 */
@RunWith(Enclosed::class)
class ParadoxLocalisationTypeTest {
    class UnitTests {
        @Test
        fun resolve_fromPath_and_byteOptimization() {
            Assert.assertNull(ParadoxLocalisationType.resolve(null as ParadoxPath?))
            Assert.assertEquals(ParadoxLocalisationType.Normal, ParadoxLocalisationType.resolve(ParadoxPath.resolve("localisation/l_english.yml")))
            Assert.assertEquals(ParadoxLocalisationType.Normal, ParadoxLocalisationType.resolve(ParadoxPath.resolve("localization/l_english.yml")))
            Assert.assertEquals(ParadoxLocalisationType.Synced, ParadoxLocalisationType.resolve(ParadoxPath.resolve("localisation_synced/l_english.yml")))
            Assert.assertEquals(ParadoxLocalisationType.Synced, ParadoxLocalisationType.resolve(ParadoxPath.resolve("localization_synced/l_english.yml")))
            Assert.assertNull(ParadoxLocalisationType.resolve(ParadoxPath.resolve("common/l_english.yml")))

            for (type in ParadoxLocalisationType.entries) {
                Assert.assertEquals(type, ParadoxLocalisationType.deoptimized(type.optimized()))
            }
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
            markFileInfo(ParadoxGameType.Stellaris, "localisation/english/l_english.yml")
            myFixture.configureByText("l_english.yml", "l_english:\n k:0 \"v\"")
            val psiFile = myFixture.file
            Assert.assertEquals(ParadoxLocalisationType.Normal, ParadoxLocalisationType.resolve(psiFile))
            Assert.assertEquals(ParadoxLocalisationType.Normal, ParadoxLocalisationType.resolve(psiFile.virtualFile))
        }
    }
}
