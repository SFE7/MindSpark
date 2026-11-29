package com.mindspark.compose.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mindspark.compose.features.billing.ui.BillingScreen
import com.mindspark.compose.features.sessions.ui.SessionsScreen
import com.mindspark.compose.ui.shell.MainScaffold
import com.mindspark.compose.ui.theme.MindSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class MainScaffoldTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomBarVisibilityAndTabNavigationAndSignOut() {
        lateinit var navController: NavHostController

        composeRule.setContent {
            MindSparkTheme {
                navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                var signedIn by remember { mutableStateOf(true) }

                MainScaffold(
                    currentRoute = currentRoute,
                    username = "alice",
                    onSelectRoute = { route ->
                        navController.navigate(route) {
                            popUpTo(Routes.HOME)
                            launchSingleTop = true
                        }
                    },
                    onSignOut = {
                        signedIn = false
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.HOME) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME
                    ) {
                        composable(Routes.LOGIN) {
                            Box(Modifier.fillMaxSize()) { Text("Login Screen") }
                        }
                        composable(Routes.HOME) {
                            Box(Modifier.fillMaxSize()) { Text("Home Screen") }
                        }
                        composable(Routes.SESSIONS) {
                            SessionsScreen()
                        }
                        composable(Routes.BILLING) {
                            BillingScreen()
                        }
                        composable(Routes.ROOM) {
                            Box(Modifier.fillMaxSize()) { Text("Room Screen") }
                        }
                    }
                }
            }
        }

        // Bottom bar visible on Home
        composeRule.onNodeWithText("Rooms").assertIsDisplayed()
        composeRule.onNodeWithText("Sessions").assertIsDisplayed()
        composeRule.onNodeWithText("Plans").assertIsDisplayed()

        // Tapping Plans opens Billing placeholder
        composeRule.onNodeWithText("Plans").performClick()
        composeRule.onNodeWithText("Plans & Billing").assertIsDisplayed()

        // Back from Billing returns Home; second Back has no previous entry (no tab cycling)
        composeRule.runOnUiThread {
            navController.popBackStack()
        }
        composeRule.onNodeWithText("Home Screen").assertIsDisplayed()
        composeRule.runOnUiThread {
            val popped = navController.popBackStack()
            assertFalse(popped)
        }

        // Hidden in Room
        composeRule.runOnUiThread {
            navController.navigate(Routes.room("room-1"))
        }
        composeRule.onNodeWithText("Room Screen").assertIsDisplayed()
        composeRule.onNodeWithText("Plans").assertDoesNotExist()

        // Return to Home, then Log out -> Login, Back does not reopen Home
        composeRule.runOnUiThread {
            navController.popBackStack()
        }
        composeRule.onNodeWithContentDescription("Account menu").performClick()
        composeRule.onNodeWithText("Log out").performClick()
        composeRule.onNodeWithText("Login Screen").assertIsDisplayed()
        composeRule.onNodeWithText("Plans").assertDoesNotExist()
        composeRule.runOnUiThread {
            val popped = navController.popBackStack()
            assertFalse(popped)
            assertEquals(Routes.LOGIN, navController.currentDestination?.route)
        }
    }
}
