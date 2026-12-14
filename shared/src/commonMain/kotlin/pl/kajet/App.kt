package pl.kajet

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import pl.kajet.di.AppContainer
import pl.kajet.model.AppSettings
import pl.kajet.ui.editor.EditorScreen
import pl.kajet.ui.home.HomeScreen
import pl.kajet.ui.subject.SubjectScreen
import pl.kajet.ui.theme.KajetTheme

@Serializable data object HomeRoute
@Serializable data class SubjectRoute(val id: Long)
@Serializable data class EditorRoute(val notebookId: Long, val page: Int = 0)

val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun App() {
    val settingsFlow = remember { AppContainer.repository.observeSettings() }
    val settings by settingsFlow.collectAsState(initial = AppSettings())
    KajetTheme(settings) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            val nav = rememberNavController()
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedScope provides this) {
                    NavHost(
                        navController = nav,
                        startDestination = HomeRoute,
                        enterTransition = { slideInHorizontally(spatial) { it / 6 } + fadeIn(effects) },
                        exitTransition = { fadeOut(effects) + scaleOut(targetScale = 0.96f) },
                        popEnterTransition = { fadeIn(effects) + scaleIn(initialScale = 0.96f) },
                        popExitTransition = { slideOutHorizontally(spatial) { it / 6 } + fadeOut(effects) },
                    ) {
                        composable<HomeRoute> {
                            CompositionLocalProvider(LocalAnimatedScope provides this) {
                                HomeScreen(
                                    onOpenSubject = { nav.navigate(SubjectRoute(it)) },
                                    onOpenNotebook = { id, page -> nav.navigate(EditorRoute(id, page)) },
                                )
                            }
                        }
                        composable<SubjectRoute> { entry ->
                            val route = entry.toRoute<SubjectRoute>()
                            CompositionLocalProvider(LocalAnimatedScope provides this) {
                                SubjectScreen(
                                    subjectId = route.id,
                                    onBack = { nav.popBackStack() },
                                    onOpenNotebook = { nav.navigate(EditorRoute(it)) },
                                )
                            }
                        }
                        composable<EditorRoute> { entry ->
                            val route = entry.toRoute<EditorRoute>()
                            EditorScreen(route.notebookId, route.page, onBack = { nav.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}

/** Shared-element helper: no-op when no transition scope is available (e.g. previews). */
@Composable
fun Modifier.sharedBounds(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalAnimatedScope.current ?: return this
    return with(shared) {
        this@sharedBounds.sharedElement(rememberSharedContentState(key), animatedVisibilityScope = anim)
    }
}
