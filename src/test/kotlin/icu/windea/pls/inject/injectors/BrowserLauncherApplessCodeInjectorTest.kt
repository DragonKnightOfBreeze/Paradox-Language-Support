package icu.windea.pls.inject.injectors

import com.intellij.ide.BrowserUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.testFramework.replaceService
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.core.codeInsight.documentation.buildDocumentation
import icu.windea.pls.inject.CodeInjector
import icu.windea.pls.inject.CodeInjectorContext
import icu.windea.pls.inject.injectors.fix.BrowserLauncherApplessCodeInjector
import icu.windea.pls.inject.supports.BaseCodeInjectorSupport
import icu.windea.pls.lang.codeInsight.documentation.CwtDocumentationLinkHandler
import icu.windea.pls.lang.codeInsight.documentation.CwtDocumentationTarget
import icu.windea.pls.lang.codeInsight.documentation.ParadoxDocumentationLinkHandler
import icu.windea.pls.lang.codeInsight.documentation.ParadoxDocumentationTarget
import icu.windea.pls.lang.codeInsight.documentation.externalLinkIcon
import icu.windea.pls.lang.tools.SpecialUrlService
import icu.windea.pls.lang.tools.SpecialUrlServiceImpl
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import javassist.ClassClassPath
import javassist.CtClass
import javassist.CtField
import javassist.CtNewConstructor
import javassist.CtNewMethod
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.net.URI

/**
 * @see BrowserLauncherApplessCodeInjector
 */
@RunWith(JUnit4::class)
class BrowserLauncherApplessCodeInjectorTest : BasePlatformTestCase(), ChronicleTestScope {
    private companion object {
        const val REAL_TARGET = "com.intellij.ide.browsers.BrowserLauncherAppless"
        const val MIRROR_ROUTING = "icu.windea.pls.inject.injectors.BrowserLauncherApplessCodeInjectorTest\$MirrorRouting"
        const val MIRROR_FALLBACK = "icu.windea.pls.inject.injectors.BrowserLauncherApplessCodeInjectorTest\$MirrorFallback"
    }

    @Before
    fun doSetUp() {
        CodeInjectorContext.classPool = CodeInjectorContext.initClassPool().also { it.appendClassPath(ClassClassPath(javaClass)) }
        CodeInjectorContext.codeInjectors.clear()
    }

    @After
    fun doTearDown() {
        CodeInjectorContext.cleanUp()
    }

    // region Helpers

    private fun findLoadedClass(classLoader: ClassLoader, className: String): Class<*>? {
        val m = ClassLoader::class.java.getDeclaredMethod("findLoadedClass", String::class.java)
        m.isAccessible = true
        return m.invoke(classLoader, className) as? Class<*>
    }

    private fun makeMirrorTargetClass(className: String): CtClass {
        val pool = CodeInjectorContext.classPool ?: error("ClassPool is not initialized")
        val ctClass = pool.makeClass(className)
        ctClass.addConstructor(CtNewConstructor.defaultConstructor(ctClass))
        ctClass.addField(CtField.make("public final java.util.List openedByOriginal = new java.util.ArrayList();", ctClass))
        ctClass.addMethod(
            CtNewMethod.make(
                "public void browse(java.net.URI uri, com.intellij.ide.browsers.WebBrowser browser, com.intellij.openapi.project.Project project) { openedByOriginal.add(uri.toString()); }",
                ctClass
            )
        )
        ctClass.stopPruning(true)
        return ctClass
    }

    private fun applyToTargetClass(injector: CodeInjector, targetClass: CtClass) {
        injector.putUserData(CodeInjectorContext.targetClassKey, targetClass)
        BaseCodeInjectorSupport().apply(injector)
        CodeInjectorContext.codeInjectors[injector.id] = injector
    }

    // endregion

    // region Bytecode Injection Tests

    @Test
    fun realTarget_resolution_and_bytecode_transformation_test() {
        // Verify that the real platform target class is not prematurely loaded in test startup
        // and that BaseCodeInjectorSupport recognizes the exact `browse(URI, WebBrowser?, Project?)` method cleanly.
        assertNull(findLoadedClass(javaClass.classLoader, REAL_TARGET))

        val pool = CodeInjectorContext.classPool ?: error("ClassPool is not initialized")
        val targetClass = pool.get(REAL_TARGET)
        try {
            val uriType = pool.get("java.net.URI")
            val webBrowserType = pool.get("com.intellij.ide.browsers.WebBrowser")
            val projectType = pool.get("com.intellij.openapi.project.Project")
            val targetMethod = targetClass.getDeclaredMethod("browse", arrayOf(uriType, webBrowserType, projectType))
            val originalCodeLength = targetMethod.methodInfo.codeAttribute.codeLength

            val injector = BrowserLauncherApplessCodeInjector()
            applyToTargetClass(injector, targetClass)

            val infos = injector.getUserData(CodeInjectorContext.injectMethodInfosKey)
            assertNotNull(infos)
            assertEquals(1, infos!!.size)
            val info = infos.values.single()
            assertEquals("browse", info.name)

            val modifiedCodeLength = targetMethod.methodInfo.codeAttribute.codeLength
            assertTrue("Expected injected prologue in browse(URI, WebBrowser?, Project?)", modifiedCodeLength > originalCodeLength)

            // Verify bytecode remains structurally valid (do not call toClass() to avoid polluting the shared JVM classloader).
            val bytes = targetClass.toBytecode()
            assertTrue(bytes.size > 4)
            assertEquals(0xCA.toByte(), bytes[0])
            assertEquals(0xFE.toByte(), bytes[1])
            assertEquals(0xBA.toByte(), bytes[2])
            assertEquals(0xBE.toByte(), bytes[3])
        } finally {
            targetClass.detach()
        }
    }

    @Test
    fun injectedBehavior_customAndStandardUrls_routing_test() {
        val openedCustomUrls = mutableListOf<Pair<String, Project?>>()
        val delegate = SpecialUrlServiceImpl()
        val recordingService = object : SpecialUrlService by delegate {
            override fun openCustomUrl(url: String, project: Project?) {
                openedCustomUrls += url to project
            }
        }
        ApplicationManager.getApplication().replaceService(SpecialUrlService::class.java, recordingService, testRootDisposable)

        val targetClass = makeMirrorTargetClass(MIRROR_ROUTING)
        val injector = BrowserLauncherApplessCodeInjector()
        applyToTargetClass(injector, targetClass)
        targetClass.toClass(javaClass.classLoader, null)
        targetClass.detach()

        val clazz = Class.forName(MIRROR_ROUTING, false, javaClass.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val webBrowserClass = Class.forName("com.intellij.ide.browsers.WebBrowser", false, javaClass.classLoader)
        val browseMethod = clazz.getMethod("browse", URI::class.java, webBrowserClass, Project::class.java)
        val openedByOriginalField = clazz.getField("openedByOriginal")

        val steamStoreUrl = "steam://store/281990"
        val steamWorkshopUpperUrl = "STEAM://openurl/https://steamcommunity.com/sharedfiles/filedetails/?id=1623423360"
        val steamLaunchUrl = "steam://launch/281990"
        val httpsUrl = "https://store.steampowered.com/app/281990/"
        val mailtoUrl = "mailto:support@example.com"

        browseMethod.invoke(instance, URI(steamStoreUrl), null, project)
        browseMethod.invoke(instance, URI(steamWorkshopUpperUrl), null, project)
        browseMethod.invoke(instance, URI(steamLaunchUrl), null, null)
        browseMethod.invoke(instance, URI(httpsUrl), null, project)
        browseMethod.invoke(instance, URI(mailtoUrl), null, project)

        assertEquals(
            listOf(
                steamStoreUrl to project,
                steamWorkshopUpperUrl to project,
                steamLaunchUrl to null,
            ),
            openedCustomUrls
        )
        assertEquals(listOf(httpsUrl, mailtoUrl), openedByOriginalField.get(instance))
    }

    @Test
    fun injectedBehavior_exceptionInInjector_gracefullyFallsBack_test() {
        val delegate = SpecialUrlServiceImpl()
        val throwingService = object : SpecialUrlService by delegate {
            override fun isCustomUrl(url: String): Boolean {
                throw IllegalStateException("Simulated injector failure")
            }
        }
        ApplicationManager.getApplication().replaceService(SpecialUrlService::class.java, throwingService, testRootDisposable)

        val targetClass = makeMirrorTargetClass(MIRROR_FALLBACK)
        val injector = BrowserLauncherApplessCodeInjector()
        applyToTargetClass(injector, targetClass)
        targetClass.toClass(javaClass.classLoader, null)
        targetClass.detach()

        val clazz = Class.forName(MIRROR_FALLBACK, false, javaClass.classLoader)
        val instance = clazz.getDeclaredConstructor().newInstance()
        val webBrowserClass = Class.forName("com.intellij.ide.browsers.WebBrowser", false, javaClass.classLoader)
        val browseMethod = clazz.getMethod("browse", URI::class.java, webBrowserClass, Project::class.java)
        val openedByOriginalField = clazz.getField("openedByOriginal")

        val steamUrl = "steam://store/281990"
        browseMethod.invoke(instance, URI(steamUrl), null, project)

        // When injector body fails, execute(...) logs warning once and continueInvocation() preserves original platform flow.
        assertEquals(listOf(steamUrl), openedByOriginalField.get(instance))
    }

    // endregion

    // region SpecialUrlService & Link Handling Tests

    @Test
    fun specialUrlService_blankAndInvalidBoundaries_test() {
        val service = SpecialUrlServiceImpl()
        // Blank or whitespace-only URLs must return immediately without throwing or spawning any process.
        service.openUrl("", project)
        service.openUrl("   \t\n  ", project)
        service.openCustomUrl("", project)
        service.openCustomUrl("   \t\n  ", project)
    }

    @Test
    fun steamUrls_parseWithBrowserUtilAndVfsUtil_test() {
        val service = SpecialUrlService.getInstance()
        val urls = listOf(
            service.getSteamGameStoreUrlInSteam("281990"),
            service.getSteamGameWorkshopUrlInSteam("281990"),
            service.getSteamWorkshopUrlInSteam("1623423360"),
            service.getSteamGameLaunchUrl("281990"),
            "STEAM://store/281990",
            "  steam://store/281990  ".trim { it <= ' ' },
        )
        for (url in urls) {
            assertTrue("Expected BrowserUtil.isAbsoluteURL to accept: $url", BrowserUtil.isAbsoluteURL(url))
            val uri = VfsUtil.toUri(url)
            assertNotNull("Expected VfsUtil.toUri to parse: $url", uri)
            assertTrue(uri!!.scheme.equals("steam", ignoreCase = true))
        }
    }

    @Test
    fun quickDocLinks_leaveSteamUrlsForPlatformBrowseFallback_test() {
        val steamStoreUrl = SpecialUrlService.getInstance().getSteamGameStoreUrlInSteam("281990")
        val scriptFile = myFixture.configureByText("test.txt", "key = value")
        scriptFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test.txt")

        val paradoxTarget = ParadoxDocumentationTarget(scriptFile, null)
        assertNull(ParadoxDocumentationLinkHandler().resolveLink(paradoxTarget, steamStoreUrl))
        val cwtTarget = CwtDocumentationTarget(scriptFile, null)
        assertNull(CwtDocumentationLinkHandler().resolveLink(cwtTarget, steamStoreUrl))

        val docHtml = buildDocumentation(hint = false) {
            link(steamStoreUrl, ChronicleBundle.message("doc.link.steam"))
            externalLinkIcon()
        }.toString()
        assertTrue(docHtml.contains("""href="steam://store/281990""""))
        assertTrue(docHtml.contains("""<icon src='ide/external_link_arrow.svg'/>"""))
    }

    // endregion
}
