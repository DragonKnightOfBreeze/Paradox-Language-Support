package icu.windea.pls.base.settings

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ChronicleProfilesSettings
 * @see ParadoxGameSettingsState
 * @see ParadoxModSettingsState
 */
@RunWith(Enclosed::class)
class ChronicleProfilesSettingsTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        @Test
        fun paradoxGameSettingsState_copyModDependencies_createsIndependentCopies() {
            val state = ParadoxGameSettingsState()
            val dep = ParadoxModDependencySettingsState().apply {
                enabled = true
                modDirectory = "C:/mods/dep1"
            }
            state.modDependencies.add(dep)

            val copied = state.copyModDependencies()
            Assert.assertEquals(1, copied.size)
            Assert.assertNotSame(dep, copied[0])
            Assert.assertTrue(copied[0].enabled)
            Assert.assertEquals("C:/mods/dep1", copied[0].modDirectory)

            copied[0].enabled = false
            copied[0].modDirectory = "C:/mods/dep2"
            Assert.assertTrue(state.modDependencies[0].enabled)
            Assert.assertEquals("C:/mods/dep1", state.modDependencies[0].modDirectory)
        }

        @Test
        fun paradoxModSettingsState_copyModDependencies_createsIndependentCopies() {
            val state = ParadoxModSettingsState()
            val dep = ParadoxModDependencySettingsState().apply {
                enabled = false
                modDirectory = "C:/mods/mod_dep"
            }
            state.modDependencies.add(dep)

            val copied = state.copyModDependencies()
            Assert.assertEquals(1, copied.size)
            Assert.assertNotSame(dep, copied[0])
            Assert.assertFalse(copied[0].enabled)
            Assert.assertEquals("C:/mods/mod_dep", copied[0].modDirectory)

            copied[0].enabled = true
            Assert.assertFalse(state.modDependencies[0].enabled)
        }

        @Test
        fun paradoxModDescriptorSettingsState_finalGameType_prefersInferredGameType() {
            val state = ParadoxModDescriptorSettingsState()
            state.gameType = ParadoxGameType.Hoi4
            state.inferredGameType = ParadoxGameType.Ck3
            Assert.assertEquals(ParadoxGameType.Ck3, state.finalGameType)

            state.inferredGameType = null
            Assert.assertEquals(ParadoxGameType.Hoi4, state.finalGameType)
        }

        @Test
        fun gameAndModSettingsState_finalGameType_returnsConfiguredGameType() {
            val gameState = ParadoxGameSettingsState().apply { gameType = ParadoxGameType.Vic3 }
            Assert.assertEquals(ParadoxGameType.Vic3, gameState.finalGameType)

            val modState = ParadoxModSettingsState().apply { gameType = ParadoxGameType.Eu4 }
            Assert.assertEquals(ParadoxGameType.Eu4, modState.finalGameType)
        }

        @Test
        fun paradoxModSettingsState_finalGameDirectory_prefersExplicitGameDirectory() {
            val modState = ParadoxModSettingsState().apply {
                gameDirectory = "C:/Games/Stellaris"
            }
            Assert.assertEquals("C:/Games/Stellaris", modState.finalGameDirectory)
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        private var savedDefaultGameType: ParadoxGameType? = null
        private var savedDefaultGameDirectories: Map<String, String>? = null

        override fun setUp() {
            super.setUp()
            val settingsState = ChronicleSettings.getInstance().state
            savedDefaultGameType = settingsState.defaultGameType
            savedDefaultGameDirectories = settingsState.defaultGameDirectories.toMap()
        }

        override fun tearDown() {
            try {
                val settingsState = ChronicleSettings.getInstance().state
                savedDefaultGameType?.let { settingsState.defaultGameType = it }
                savedDefaultGameDirectories?.let {
                    settingsState.defaultGameDirectories.clear()
                    settingsState.defaultGameDirectories.putAll(it)
                }
            } finally {
                super.tearDown()
            }
        }

        @Test
        fun finalGameType_fallsBackToDefaultGameType() {
            val settingsState = ChronicleSettings.getInstance().state
            settingsState.defaultGameType = ParadoxGameType.Hoi4

            Assert.assertEquals(ParadoxGameType.Hoi4, ParadoxGameDescriptorSettingsState().finalGameType)
            Assert.assertEquals(ParadoxGameType.Hoi4, ParadoxModDescriptorSettingsState().finalGameType)
            Assert.assertEquals(ParadoxGameType.Hoi4, ParadoxGameSettingsState().finalGameType)
            Assert.assertEquals(ParadoxGameType.Hoi4, ParadoxModSettingsState().finalGameType)
        }

        @Test
        fun paradoxModSettingsState_finalGameDirectory_fallsBackToDefaultGameDirectory() {
            val settingsState = ChronicleSettings.getInstance().state
            settingsState.defaultGameDirectories[ParadoxGameType.Ck3.id] = "D:/Games/CK3"

            val modState = ParadoxModSettingsState().apply {
                gameType = ParadoxGameType.Ck3
                gameDirectory = ""
            }
            Assert.assertEquals("D:/Games/CK3", modState.finalGameDirectory)
        }
    }
}
