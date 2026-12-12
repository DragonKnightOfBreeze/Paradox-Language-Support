package icu.windea.pls.lang.roots

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleIcons
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigGroupLibrary
 * @see CwtConfigGroupLibraryProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigGroupLibraryTest : BasePlatformTestCase() {
    private var oldRoots: Set<VirtualFile> = emptySet()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        oldRoots = CwtConfigGroupLibraryService.getInstance(project).library.roots
    }

    @After
    fun doTearDown() {
        CwtConfigGroupLibraryService.getInstance(project).library.roots = oldRoots
    }

    @Test
    fun libraryMetadataAndEquality_matchProjectIdentity() {
        val libA = CwtConfigGroupLibrary(project)
        val libB = CwtConfigGroupLibrary(project)
        val root = LightVirtualFile("cwt_root")
        libA.roots = setOf(root)

        assertEquals(setOf(root), libA.sourceRoots.toSet())
        assertTrue(libA.isShowInExternalLibrariesNode)
        assertEquals(ChronicleIcons.General.Library, libA.getIcon(false))
        assertEquals(ChronicleBundle.message("configGroup.library.name"), libA.presentableText)
        assertEquals(libA, libB)
        assertEquals(libA.hashCode(), libB.hashCode())
        assertFalse(libA.equals("not_a_library"))
    }

    @Test
    fun libraryProvider_returnsEmptyWhenNoRootsAndSingletonWhenPopulated() {
        val provider = CwtConfigGroupLibraryProvider()
        val library = CwtConfigGroupLibraryService.getInstance(project).library

        library.roots = emptySet()
        assertTrue(provider.getAdditionalProjectLibraries(project).isEmpty())
        assertTrue(provider.getRootsToWatch(project).isEmpty())

        val root = LightVirtualFile("cwt_repo_root")
        library.roots = setOf(root)
        assertEquals(listOf(library), provider.getAdditionalProjectLibraries(project).toList())
        assertEquals(setOf(root), provider.getRootsToWatch(project).toSet())
    }
}
