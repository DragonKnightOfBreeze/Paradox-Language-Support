package icu.windea.pls.lang.inspections.script.scope

import com.intellij.openapi.application.runWriteAction
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
import icu.windea.pls.model.ParadoxModSource
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see ConflictingScopeContextInferenceInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ConflictingScopeContextInferenceInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(ConflictingScopeContextInferenceInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Inference Helpers

    private fun createModRootInfo(): ParadoxRootInfo.Mod {
        val modDir = runWriteAction { myFixture.tempDirFixture.findOrCreateDir("mod") }
        val metadata = object : ParadoxRootMetadata.Mod {
            override val name = "TestMod"
            override val version = "1.0"
            override val rootPath = Path.of("mod")
            override val infoPath: Path? = null
            override val info = null
            override val infoPresentablePath: String? = null
            override val gameTypeInfo = ParadoxGameTypeInfo(ParadoxGameType.Stellaris) { "Stellaris" }
            override val supportedVersion = "*"
            override val picture: String? = null
            override val tags = emptySet<String>()
            override val remoteId: String? = null
            override val source = ParadoxModSource.Local
        }
        val rootInfo = ParadoxRootInfo.Mod(modDir, metadata)
        ParadoxAnalysisInjectionManager.injectRootInfo(modDir, rootInfo)
        ParadoxAnalysisInjectionManager.injectFileInfo(modDir, rootInfo, "")
        return rootInfo
    }

    // endregion

    // region Event Inference Checks

    @Test
    fun consistentEventInvocation_noWarning() {
        val inferenceSettings = ChronicleSettings.getInstance().state.inference
        val old = inferenceSettings.scopeContextForEvents
        inferenceSettings.scopeContextForEvents = true
        try {
            val modRootInfo = createModRootInfo()
            markFileInfo(modRootInfo, "events/test_events.txt")
            val eventsFile = myFixture.addFileToProject(
                "mod/events/test_events.txt",
                """
                namespace = test
                country_event = {
                    id = test.1
                    immediate = {
                        country_event = { id = test.2 }
                    }
                }
                country_event = {
                    id = test.2
                }
                """.trimIndent(),
            )
            ParadoxAnalysisInjectionManager.injectFileInfo(eventsFile.virtualFile, modRootInfo, "events/test_events.txt")
            FileBasedIndex.getInstance().requestReindex(eventsFile.virtualFile)
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.configureFromExistingVirtualFile(eventsFile.virtualFile)
            myFixture.checkHighlighting()
        } finally {
            inferenceSettings.scopeContextForEvents = old
        }
    }

    @Test
    fun conflictingEventInvocation_reportsWarning() {
        val inferenceSettings = ChronicleSettings.getInstance().state.inference
        val old = inferenceSettings.scopeContextForEvents
        inferenceSettings.scopeContextForEvents = true
        try {
            val modRootInfo = createModRootInfo()
            markFileInfo(modRootInfo, "events/test_events.txt")
            val eventsFile = myFixture.addFileToProject(
                "mod/events/test_events.txt",
                """
                namespace = test
                country_event = {
                    id = test.1
                    immediate = {
                        country_event = { id = test.3 }
                    }
                }
                planet_event = {
                    id = test.2
                    immediate = {
                        country_event = { id = test.3 }
                    }
                }
                country_event = {
                    id = test.3
                }
                """.trimIndent(),
            )
            ParadoxAnalysisInjectionManager.injectFileInfo(eventsFile.virtualFile, modRootInfo, "events/test_events.txt")
            FileBasedIndex.getInstance().requestReindex(eventsFile.virtualFile)
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.configureFromExistingVirtualFile(eventsFile.virtualFile)
            val highlights = myFixture.doHighlighting()
            assertTrue(highlights.any { !it.description.isNullOrEmpty() })
        } finally {
            inferenceSettings.scopeContextForEvents = old
        }
    }

    // endregion
}
