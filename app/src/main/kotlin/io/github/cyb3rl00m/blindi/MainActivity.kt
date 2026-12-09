package io.github.cyb3rl00m.blindi

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import dagger.hilt.android.AndroidEntryPoint
import io.github.cyb3rl00m.blindi.core.flows.LockMode
import io.github.cyb3rl00m.blindi.core.flows.LockStore
import io.github.cyb3rl00m.blindi.core.flows.UnlockScreen
import javax.inject.Inject
import io.github.cyb3rl00m.blindi.core.flows.SetupPrefs
import io.github.cyb3rl00m.blindi.core.ui.BlindiSplash
import io.github.cyb3rl00m.blindi.core.ui.theme.BlindiTheme
import io.github.cyb3rl00m.blindi.feature.onboarding.OnboardingScreen
import io.github.cyb3rl00m.blindi.navigation.BlindiApp

private enum class Stage { SPLASH, SETUP, APP }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var lock: LockStore

    override fun onStart() {
        super.onStart()
        lock.returnedToForeground()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) lock.movedToBackground()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val prefs = SetupPrefs(this)
        setContent {
            BlindiTheme {
                var stage by rememberSaveable { mutableStateOf(Stage.SPLASH) }
                val afterSplash = { if (prefs.done) Stage.APP else Stage.SETUP }
                val locked by lock.locked.collectAsState()
                Box {
                AnimatedContent(
                    targetState = stage,
                    transitionSpec = { (fadeIn(tween(450)) + scaleIn(tween(450), initialScale = 0.96f)) togetherWith fadeOut(tween(250)) },
                    label = "stage",
                ) { current ->
                    when (current) {
                        Stage.SPLASH -> BlindiSplash(onFinished = { stage = afterSplash() })
                        Stage.SETUP -> OnboardingScreen(onFinished = { stage = Stage.APP })
                        Stage.APP -> BlindiApp(onRunSetup = { stage = Stage.SETUP })
                    }
                }
                // Drawn over the app, so screens keep their state (for example a replacement in progress).
                AnimatedVisibility(locked && stage != Stage.SPLASH, enter = fadeIn(tween(200)), exit = fadeOut(tween(300))) {
                    BackHandler { finish() }
                    UnlockScreen(
                        "BLIND-I is locked",
                        if (lock.blindiMode == LockMode.PIN_OR_BIOMETRIC) "Enter your PIN or use your fingerprint." else "Enter your PIN.",
                        lock.blindiMode == LockMode.PIN_OR_BIOMETRIC, lock, onUnlocked = lock::unlock,
                    )
                }
                }
            }
        }
    }
}
