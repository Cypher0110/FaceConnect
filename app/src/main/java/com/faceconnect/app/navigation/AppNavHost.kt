package com.faceconnect.app.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.faceconnect.app.camera.ScanMode
import com.faceconnect.app.presentation.editprofile.EditProfileScreen
import com.faceconnect.app.presentation.facecapture.FaceCaptureScreen
import com.faceconnect.app.presentation.home.HomeScreen
import com.faceconnect.app.presentation.login.LoginScreen
import com.faceconnect.app.presentation.profile.ProfileScreen
import com.faceconnect.app.presentation.settings.SettingsScreen
import com.faceconnect.app.presentation.signup.SignupScreen

object Routes {
    const val LOGIN = "login?username={username}&created={created}"
    const val SIGNUP = "signup"
    const val FACE_CAPTURE = "face_capture/{mode}"
    const val HOME = "home"
    const val PROFILE = "profile/{userId}"
    const val EDIT_PROFILE = "edit_profile"
    const val SETTINGS = "settings"

    fun login(createdUsername: String? = null) =
        if (createdUsername == null) "login" else "login?username=${Uri.encode(createdUsername)}&created=true"

    fun faceCapture(mode: ScanMode) = "face_capture/${mode.name}"

    fun profile(userId: String) = "profile/$userId"
}

@Composable
fun AppNavHost(
    startDestination: String = Routes.LOGIN,
    navController: NavHostController = rememberNavController()
) {
    NavHost(navController = navController, startDestination = startDestination) {

        composable(
            route = Routes.LOGIN,
            arguments = listOf(
                navArgument("username") { type = NavType.StringType; defaultValue = "" },
                navArgument("created") { type = NavType.BoolType; defaultValue = false }
            )
        ) {
            LoginScreen(
                onLoggedIn = { navController.navigateClearingBackStack(Routes.HOME) },
                onSignUp = { navController.navigate(Routes.SIGNUP) }
            )
        }

        composable(Routes.SIGNUP) {
            SignupScreen(
                onSignedUp = { username -> navController.navigateClearingBackStack(Routes.login(username)) },
                onBack = { navController.popBackStack() },
                onScanFace = { navController.navigate(Routes.faceCapture(ScanMode.ENROLL)) }
            )
        }

        composable(
            route = Routes.FACE_CAPTURE,
            arguments = listOf(navArgument("mode") { type = NavType.StringType })
        ) {
            FaceCaptureScreen(
                onDone = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                onUserClick = { id -> navController.navigate(Routes.profile(id)) },
                onLensClick = { navController.navigate(Routes.faceCapture(ScanMode.SEARCH)) },
                onMyProfileClick = { id -> navController.navigate(Routes.profile(id)) }
            )
        }

        composable(
            route = Routes.PROFILE,
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onLoggedOut = { navController.navigateClearingBackStack(Routes.login()) },
                onEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onLoggedOut = { navController.navigateClearingBackStack(Routes.login()) }
            )
        }

        composable(Routes.EDIT_PROFILE) {
            EditProfileScreen(onDone = { navController.popBackStack() })
        }
    }
}

private fun NavHostController.navigateClearingBackStack(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
    }
}
