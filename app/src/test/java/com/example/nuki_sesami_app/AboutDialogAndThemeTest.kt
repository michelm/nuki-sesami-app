package com.example.nuki_sesami_app

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import com.example.nuki_sesami_app.ui.misc.LinkedAnnotatedString
import com.example.nuki_sesami_app.ui.theme.NukiSesamiAppTheme
import com.example.nuki_sesami_app.ui.views.AboutDialog
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AboutDialogAndThemeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun contrastRatio(first: Color, second: Color): Float {
        val l1 = first.luminance()
        val l2 = second.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    @Test
    fun linkedAnnotatedStringAnnotatesOnlyMatchingSegment() {
        var result: AnnotatedString? = null

        composeRule.setContent {
            NukiSesamiAppTheme(darkTheme = false, dynamicColor = false) {
                result = LinkedAnnotatedString(
                    source = "See nuki-sesami-app on GitHub.",
                    segment = "nuki-sesami-app",
                    link = "https://github.com/michelm/nuki-sesami-app"
                ).create()
            }
        }

        val annotated = result
        assertNotNull(annotated)
        val links = annotated!!.getStringAnnotations(LinkedAnnotatedString.LINK_TAG_URL, 0, annotated.length)
        assertEquals(1, links.size)
        assertEquals(4, links[0].start)
        assertEquals(19, links[0].end)
        assertEquals("https://github.com/michelm/nuki-sesami-app", links[0].item)
        assertTrue(annotated.getStringAnnotations(LinkedAnnotatedString.LINK_TAG_URL, 0, 3).isEmpty())
        assertTrue(
            annotated.getStringAnnotations(LinkedAnnotatedString.LINK_TAG_URL, 20, annotated.length).isEmpty()
        )
    }

    @Test
    fun linkedAnnotatedStringHandlesMissingOrEmptySegmentWithoutCrashing() {
        var missingResult: AnnotatedString? = null
        var emptyResult: AnnotatedString? = null

        composeRule.setContent {
            NukiSesamiAppTheme(darkTheme = false, dynamicColor = false) {
                missingResult = LinkedAnnotatedString(
                    source = "Plain description text",
                    segment = "not-present",
                    link = "https://example.com"
                ).create()
                emptyResult = LinkedAnnotatedString(
                    source = "Plain description text",
                    segment = "",
                    link = "https://example.com"
                ).create()
            }
        }

        assertEquals("Plain description text", missingResult!!.text)
        assertTrue(
            missingResult!!.getStringAnnotations(
                LinkedAnnotatedString.LINK_TAG_URL,
                0,
                missingResult!!.length
            ).isEmpty()
        )
        assertEquals("Plain description text", emptyResult!!.text)
        assertTrue(
            emptyResult!!.getStringAnnotations(
                LinkedAnnotatedString.LINK_TAG_URL,
                0,
                emptyResult!!.length
            ).isEmpty()
        )
    }

    @Test
    fun aboutDialogOpensUrlOnlyWhenLinkSpanIsClicked() {
        val openedUrls = mutableListOf<String>()
        val recordingUriHandler = object : UriHandler {
            override fun openUri(uri: String) {
                openedUrls.add(uri)
            }
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides recordingUriHandler) {
                NukiSesamiAppTheme(darkTheme = false, dynamicColor = false) {
                    AboutDialog(onDismissRequest = {})
                }
            }
        }

        val descriptionNode = composeRule.onNodeWithText("nuki-sesami-app", substring = true)

        // Clicking plain text at the top-left of the paragraph must not open the link
        descriptionNode.performTouchInput { click(Offset(2f, 2f)) }
        composeRule.waitForIdle()
        assertTrue("Expected no URL opened for non-link tap, got $openedUrls", openedUrls.isEmpty())

        // Clicking the link annotation span must open the GitHub repository URL
        val layoutResults = mutableListOf<TextLayoutResult>()
        descriptionNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layoutResults)
        val layout = layoutResults.first()
        val linkCharIndex = layout.layoutInput.text.text.indexOf("nuki-sesami-app") + 4
        val linkCenter = layout.getBoundingBox(linkCharIndex).center
        descriptionNode.performTouchInput { click(linkCenter) }
        composeRule.waitForIdle()
        assertEquals(listOf("https://github.com/michelm/nuki-sesami-app"), openedUrls)
    }

    @Test
    fun fallbackDarkColorSchemeHasDarkSurfacesAndReadableContrast() {
        var scheme: ColorScheme? = null

        composeRule.setContent {
            NukiSesamiAppTheme(darkTheme = true, dynamicColor = false) {
                scheme = MaterialTheme.colorScheme
            }
        }

        val dark = scheme
        assertNotNull(dark)
        assertTrue("Dark background should be dark", dark!!.background.luminance() < 0.1f)
        assertTrue("Dark surface should be dark", dark.surface.luminance() < 0.1f)
        assertTrue(
            "onBackground/background contrast must meet WCAG AA (>= 4.5)",
            contrastRatio(dark.onBackground, dark.background) >= 4.5f
        )
        assertTrue(
            "onSurface/surface contrast must meet WCAG AA (>= 4.5)",
            contrastRatio(dark.onSurface, dark.surface) >= 4.5f
        )
        assertTrue(
            "onPrimary/primary contrast must meet WCAG AA (>= 4.5)",
            contrastRatio(dark.onPrimary, dark.primary) >= 4.5f
        )
    }
}
