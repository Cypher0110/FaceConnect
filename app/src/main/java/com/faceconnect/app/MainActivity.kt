package com.faceconnect.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.faceconnect.app.navigation.AppNavHost
import com.faceconnect.app.navigation.Routes
import com.faceconnect.app.presentation.theme.FaceConnectTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FaceConnectTheme {
                // The app always opens on the login page.
                AppNavHost(startDestination = Routes.LOGIN)
            }
        }
    }
}
