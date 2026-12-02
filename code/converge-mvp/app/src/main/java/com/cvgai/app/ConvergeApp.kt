package com.cvgai.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.cvgai.app.core.design.CVGAITheme
import com.cvgai.app.core.i18n.AppPrefs
import com.cvgai.app.core.nav.Routes
import com.cvgai.app.core.state.AppState
import com.cvgai.app.feature.compare.CompareScreen
import com.cvgai.app.feature.debate.DebateRunScreen
import com.cvgai.app.feature.debate.DebateSetupScreen
import com.cvgai.app.feature.onboarding.OnboardingScreen
import com.cvgai.app.feature.providers.ProvidersScreen
import com.cvgai.app.feature.report.ChiefReportScreen
import com.cvgai.app.feature.settings.SettingsScreen
import com.cvgai.app.feature.workbench.WorkbenchScreen
import com.cvgai.app.feature.workspace.WorkspaceScreen

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
fun ConvergeApp() {
    val context = LocalContext.current
    val state = remember { AppState(context) }
    val navController = rememberNavController()
    val dark = state.darkTheme ?: isSystemInDarkTheme()
    val density = LocalDensity.current

    LaunchedEffect(Unit) { state.loadFromDisk() }

    fun applyLanguage(tag: String?) {
        state.languageTag = tag
        AppPrefs.setLanguageTag(context, tag)
        context.findActivity()?.recreate()
    }

    CVGAITheme(darkTheme = dark) {
        CompositionLocalProvider(
            LocalDensity provides Density(density = density.density, fontScale = state.fontScale ?: density.fontScale)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                NavHost(
                    navController = navController,
                    startDestination = if (state.onboarded) Routes.WORKBENCH else Routes.ONBOARDING
                ) {
                    composable(Routes.ONBOARDING) {
                        OnboardingScreen(
                            state = state,
                            onLanguageChange = { applyLanguage(it) },
                            onStart = {
                                state.onboarded = true
                                AppPrefs.setOnboarded(context, true)
                                navController.navigate(Routes.WORKBENCH) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            }
                        )
                    }
                    composable(Routes.WORKBENCH) {
                        WorkbenchScreen(
                            state = state,
                            onNewTask = { navController.navigate(Routes.WORKSPACE) },
                            onDebate = { navController.navigate(Routes.DEBATE_SETUP) },
                            onReports = { navController.navigate(Routes.REPORT) },
                            onCompare = { navController.navigate(Routes.COMPARE) },
                            onProviders = { navController.navigate(Routes.PROVIDERS) },
                            onSettings = { navController.navigate(Routes.SETTINGS) }
                        )
                    }
                    composable(Routes.WORKSPACE) {
                        WorkspaceScreen(state = state, onBack = { navController.popBackStack() })
                    }
                    composable(Routes.PROVIDERS) {
                        ProvidersScreen(state = state, onBack = { navController.popBackStack() })
                    }
                    composable(Routes.DEBATE_SETUP) {
                        DebateSetupScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onStart = {
                                state.startRealDebate()
                                navController.navigate(Routes.DEBATE_RUN)
                            }
                        )
                    }
                    composable(Routes.DEBATE_RUN) {
                        DebateRunScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onReport = { navController.navigate(Routes.REPORT) { launchSingleTop = true } }
                        )
                    }
                    composable(Routes.REPORT) {
                        ChiefReportScreen(state = state, onBack = { navController.popBackStack() })
                    }
                    composable(Routes.COMPARE) {
                        CompareScreen(state = state, onBack = { navController.popBackStack() })
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            state = state,
                            onBack = { navController.popBackStack() },
                            onLanguageChange = { applyLanguage(it) },
                            onDarkThemeChange = {
                                state.darkTheme = it
                                AppPrefs.setDarkTheme(context, it)
                            },
                            onFontScaleChange = {
                                state.fontScale = it
                                AppPrefs.setFontScale(context, it)
                            },
                            onClearData = {
                                state.sessions.forEach { it.messages.clear() }
                                state.dataCleared = true
                            }
                        )
                    }
                }
            }
        }
    }
}
