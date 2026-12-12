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
 * @see ParadoxLibrary
 * @see ParadoxLibraryProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLibraryTest : BasePlatformTestCase() {
    private var oldRoots: Set<VirtualFile> = emptySet()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        oldRoots = ParadoxLibraryService.getInstance(project).library.roots
    }

    @After
    fun doTearDown() {
        ParadoxLibraryService.getInstance(project).library.roots = oldRoots
    }

    @Test
    fun libraryMetadataAndEquality_matchProjectIdentity() {
        val libA = ParadoxLibrary(project)
        val libB = ParadoxLibrary(project)
        val root = LightVirtualFile("game_root")
        libA.roots = setOf(root)

        assertEquals(setOf(root), libA.sourceRoots.toSet())
        assertTrue(libA.isShowInExternalLibrariesNode)
        assertEquals(ChronicleIcons.General.Library, libA.getIcon(false))
        assertEquals(ChronicleBundle.message("library.name"), libA.presentableText)
        assertEquals(libA, libB)
        assertEquals(libA.hashCode(), libB.hashCode())
        assertFalse(libA.equals("not_a_library"))
    }

    @Test
    fun libraryProvider_returnsEmptyWhenNoRootsAndSingletonWhenPopulated() {
        val provider = ParadoxLibraryProvider()
        val library = ParadoxLibraryService.getInstance(project).library

        library.roots = emptySet()
        assertTrue(provider.getAdditionalProjectLibraries(project).isEmpty())
        assertTrue(provider.getRootsToWatch(project).isEmpty())

        val root = LightVirtualFile("dep_root")
        library.roots = setOf(root)
        assertEquals(listOf(library), provider.getAdditionalProjectLibraries(project).toList())
        assertEquals(setOf(root), provider.getRootsToWatch(project).toSet())
    }
}
