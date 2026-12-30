package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `mainActivity launches and renders every tab without crashing`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scan_now_button").assertExists()

        composeRule.onNodeWithTag("nav_peers").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_net_off").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("virtual_node_id_text").assertExists()

        composeRule.onNodeWithTag("nav_logs").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_sync").performClick()
        composeRule.waitForIdle()
    }
}
