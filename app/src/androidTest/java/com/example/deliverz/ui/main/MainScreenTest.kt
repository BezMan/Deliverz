package com.example.deliverz.ui.main

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.deliverz.MainActivity
import org.junit.Rule
import org.junit.Test

/** UI tests for the main application entry point. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun appStarts_dashboardIsVisible() {
    composeTestRule.onNodeWithText("Robot Dashboard").assertExists()
  }
}
