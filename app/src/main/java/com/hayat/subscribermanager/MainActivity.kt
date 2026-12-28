package com.hayat.subscribermanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hayat.subscribermanager.ui.screens.SubscriberFormScreen
import com.hayat.subscribermanager.ui.screens.SubscriberListScreen
import com.hayat.subscribermanager.ui.theme.SubscriberManagerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SubscriberViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SubscriberManagerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        AppNavHost(viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun AppNavHost(viewModel: SubscriberViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "list") {
        composable("list") {
            SubscriberListScreen(
                viewModel = viewModel,
                onAddClick = { navController.navigate("form") },
                onEditClick = { id -> navController.navigate("form?id=$id") }
            )
        }
        composable(
            route = "form?id={id}",
            arguments = listOf(navArgument("id") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            })
        ) { backStackEntry ->
            val idArg = backStackEntry.arguments?.getString("id")?.toLongOrNull()
            SubscriberFormScreen(
                viewModel = viewModel,
                subscriberId = idArg,
                onDone = { navController.popBackStack() }
            )
        }
    }
}
