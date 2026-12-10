/*
 * LafdaDrive - personal offline organiser for online drama/disputes.
 * Copyright (C) 2026 Avinash
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.avinashverse6.lafdadrive.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.avinashverse6.lafdadrive.ui.lafda.LafdaDetailScreen
import io.github.avinashverse6.lafdadrive.ui.lafda.LafdaEditScreen
import io.github.avinashverse6.lafdadrive.ui.lafda.LafdaListScreen
import io.github.avinashverse6.lafdadrive.ui.lock.LockScreen
import io.github.avinashverse6.lafdadrive.ui.profile.ProfileDetailScreen
import io.github.avinashverse6.lafdadrive.ui.profile.ProfileEditScreen
import io.github.avinashverse6.lafdadrive.ui.profile.ProfileListScreen
import io.github.avinashverse6.lafdadrive.ui.recording.CallImportScreen

object Routes {
    const val LOCK = "lock"
    const val PIN_SETUP = "pinSetup"
    const val LAFDA_LIST = "lafdass"
    const val LAFDA_DETAIL = "lafda/{id}"
    const val LAFDA_NEW = "lafda/new"
    const val LAFDA_EDIT = "lafda/{id}/edit"
    const val PROFILE_LIST = "profiles"
    const val PROFILE_DETAIL = "profile/{id}"
    const val PROFILE_NEW = "profile/new"
    const val PROFILE_EDIT = "profile/{id}/edit"
    const val IMPORT_RECORDINGS = "importRecordings"

    fun lafdaDetail(id: Long) = "lafda/$id"
    fun lafdaEdit(id: Long) = "lafda/$id/edit"
    fun profileDetail(id: Long) = "profile/$id"
    fun profileEdit(id: Long) = "profile/$id/edit"
}

@Composable
fun LafdaDriveNavGraph(startDestination: String) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = startDestination) {

        composable(Routes.LOCK) {
            LockScreen(
                setupMode = false,
                onUnlocked = {
                    navController.navigate(Routes.LAFDA_LIST) {
                        popUpTo(Routes.LOCK) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.PIN_SETUP) {
            LockScreen(
                setupMode = true,
                onUnlocked = { navController.popBackStack() }
            )
        }

        composable(Routes.LAFDA_LIST) {
            LafdaListScreen(
                onLafdaClick = { navController.navigate(Routes.lafdaDetail(it)) },
                onAddLafda = { navController.navigate(Routes.LAFDA_NEW) },
                onProfilesClick = { navController.navigate(Routes.PROFILE_LIST) },
                onImportRecordingsClick = { navController.navigate(Routes.IMPORT_RECORDINGS) },
                onLockClick = { navController.navigate(Routes.LOCK) },
                onPinSetupClick = { navController.navigate(Routes.PIN_SETUP) }
            )
        }

        composable(
            route = Routes.LAFDA_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            LafdaDetailScreen(
                lafdaId = id,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.lafdaEdit(id)) },
                onProfileClick = { navController.navigate(Routes.profileDetail(it)) }
            )
        }

        composable(Routes.LAFDA_NEW) {
            LafdaEditScreen(
                lafdaId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.LAFDA_EDIT,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            LafdaEditScreen(
                lafdaId = id,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(Routes.PROFILE_LIST) {
            ProfileListScreen(
                onBack = { navController.popBackStack() },
                onProfileClick = { navController.navigate(Routes.profileDetail(it)) },
                onAddProfile = { navController.navigate(Routes.PROFILE_NEW) }
            )
        }

        composable(Routes.PROFILE_NEW) {
            ProfileEditScreen(
                profileId = null,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.PROFILE_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            ProfileDetailScreen(
                profileId = id,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.profileEdit(id)) },
                onLafdaClick = { navController.navigate(Routes.lafdaDetail(it)) }
            )
        }

        composable(
            route = Routes.PROFILE_EDIT,
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            ProfileEditScreen(
                profileId = id,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable(Routes.IMPORT_RECORDINGS) {
            CallImportScreen(onBack = { navController.popBackStack() })
        }
    }
}
