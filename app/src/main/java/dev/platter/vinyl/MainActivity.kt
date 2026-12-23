package dev.platter.vinyl

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.platter.vinyl.model.DarkModePreference
import dev.platter.vinyl.ui.navigation.PlatterAppRoot
import dev.platter.vinyl.viewmodel.PlatterViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PlatterViewModel by viewModels()

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.actions.onPermissionResult(hasAudioPermission())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel.actions.onPermissionResult(hasAudioPermission())

        setContent {
            val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
            val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val eqState by viewModel.eqState.collectAsStateWithLifecycle()
            val listeningStats by viewModel.listeningStats.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = settings.themeSource.forcedDark ?: when (settings.darkMode) {
                DarkModePreference.SYSTEM -> systemDark
                DarkModePreference.DARK -> true
                DarkModePreference.LIGHT -> false
            }

            LaunchedEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            PlatterAppRoot(
                playbackState = playbackState,
                libraryState = libraryState,
                settings = settings,
                eqState = eqState,
                actions = viewModel.actions,
                onRequestAudioPermission = ::requestAudioPermissions,
                listeningStats = listeningStats,
                playbackPositionMs = viewModel.playbackPositionMs
            )
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.actions.onPermissionResult(hasAudioPermission())
    }

    private fun requiredAudioPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, requiredAudioPermission()) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestAudioPermissions() {
        val perms = buildList {
            add(requiredAudioPermission())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionsLauncher.launch(perms.toTypedArray())
    }
}
