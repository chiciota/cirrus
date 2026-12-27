package io.github.chiciota.cirrus

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dagger.hilt.android.AndroidEntryPoint
import io.github.chiciota.cirrus.ui.home.HomeScreen
import io.github.chiciota.cirrus.ui.home.HomeUiState
import io.github.chiciota.cirrus.ui.home.HomeViewModel
import io.github.chiciota.cirrus.ui.navigation.CirrusDestination
import io.github.chiciota.cirrus.ui.theme.CirrusTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            CirrusApp(activity = this)
        }
    }
}

@Composable
private fun CirrusApp(activity: ComponentActivity) {
    val backStack = rememberNavBackStack(CirrusDestination.Home)

    NavDisplay(
        backStack = backStack,
        onBack = {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<CirrusDestination.Home> {
                val viewModel: HomeViewModel = viewModel(
                    factory = activity.defaultViewModelProviderFactory,
                )
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val atmosphere = (uiState as? HomeUiState.Content)?.atmosphere

                CirrusTheme(atmosphere = atmosphere) {
                    HomeScreen(
                        uiState = uiState,
                        onRefresh = { viewModel.refreshStaleForecasts(force = true) },
                        onAddDefaultPlace = { viewModel.addDefaultPlace() },
                    )
                }
            }
        },
    )
}
