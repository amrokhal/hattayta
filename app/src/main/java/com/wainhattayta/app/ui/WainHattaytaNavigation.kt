package com.wainhattayta.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.wainhattayta.app.R
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.wainhattayta.app.data.Places
import com.wainhattayta.app.wainContainer
import com.wainhattayta.app.ui.capture.CaptureScreen
import com.wainhattayta.app.ui.capture.CaptureViewModel
import com.wainhattayta.app.ui.checkin.CheckInScreen
import com.wainhattayta.app.ui.checkin.CheckInViewModel
import com.wainhattayta.app.ui.history.HistoryScreen
import com.wainhattayta.app.ui.history.HistoryViewModel
import com.wainhattayta.app.ui.edit.EditItemScreen
import com.wainhattayta.app.ui.edit.EditItemViewModel
import com.wainhattayta.app.ui.home.BackupViewModel
import com.wainhattayta.app.ui.home.HomeScreen
import com.wainhattayta.app.ui.home.HomeViewModel
import com.wainhattayta.app.ui.photo.PhotoScreen
import com.wainhattayta.app.ui.places.PlacesScreen
import com.wainhattayta.app.ui.places.PlacesViewModel
import kotlinx.serialization.Serializable

// Navigation 3: the back stack is just a list of @Serializable keys that we own.
@Serializable data object HomeRoute : NavKey
@Serializable data object HistoryRoute : NavKey
/** The camera; [forPlacePhoto] = taking the "where it is" photo for the form underneath. */
@Serializable data class CaptureRoute(val forPlacePhoto: Boolean = false) : NavKey
@Serializable data object PlacesRoute : NavKey
@Serializable data object CheckInRoute : NavKey
/** A photo full screen; [description] is read out by TalkBack (item name or place). */
@Serializable data class PhotoRoute(val path: String, val description: String? = null) : NavKey
@Serializable data class EditRoute(val itemId: Long? = null, val photoPath: String? = null) : NavKey

@Composable
fun WainHattaytaNavigation(
    startWithCamera: Boolean,
    startWithSearch: Boolean = false,
    startVoiceSearch: Boolean = false,
) {
    val container = LocalContext.current.wainContainer
    // Single call site, so the saved back stack is restored after rotation / process death;
    // the initial keys only matter on first launch.
    val initial: Array<NavKey> = if (startWithCamera) arrayOf(HomeRoute, CaptureRoute()) else arrayOf(HomeRoute)
    val backStack = rememberNavBackStack(*initial)

    // The place being browsed on Home. Lives here (not in Home's ViewModel) because the Places
    // screen sets it, and rememberSaveable keeps it across rotation and process death.
    var placeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // A "where it is" photo on its way from the camera back to the form below it.
    var placePhotoResult by rememberSaveable { mutableStateOf<String?>(null) }

    fun popToHome() {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            // Each screen gets its own ViewModelStore, cleared when popped.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<HomeRoute> {
                HomeScreen(
                    viewModel = viewModel {
                        HomeViewModel(
                            repository = container.repository,
                            backupStatus = container.backupStatus,
                            sortStore = container.itemSort,
                            checkInStore = container.checkIns,
                            appScope = container.appScope,
                            initialPlace = placeFilter,
                        )
                    },
                    backupViewModel = viewModel { BackupViewModel(container.backup) },
                    placeFilter = placeFilter,
                    onClearPlaceFilter = { placeFilter = null },
                    onCapture = { backStack.add(CaptureRoute()) },
                    onOpenItem = { id -> backStack.add(EditRoute(itemId = id)) },
                    onOpenPlaces = { backStack.add(PlacesRoute) },
                    onOpenHistory = { backStack.add(HistoryRoute) },
                    onReviewCheckIns = { backStack.add(CheckInRoute) },
                    focusSearch = startWithSearch || startVoiceSearch,
                    autoVoiceSearch = startVoiceSearch,
                )
            }
            entry<HistoryRoute> {
                HistoryScreen(
                    viewModel = viewModel { HistoryViewModel(container.repository) },
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<CheckInRoute> {
                CheckInScreen(
                    viewModel = viewModel { CheckInViewModel(container.repository, container.appScope) },
                    onBack = { backStack.removeLastOrNull() },
                    onOpenPhoto = { path, description -> backStack.add(PhotoRoute(path, description)) },
                )
            }
            entry<PhotoRoute> { route ->
                PhotoScreen(path = route.path, description = route.description, onClose = { backStack.removeLastOrNull() })
            }
            entry<PlacesRoute> {
                PlacesScreen(
                    viewModel = viewModel { PlacesViewModel(container.repository) },
                    onPick = { place ->
                        placeFilter = place
                        backStack.removeLastOrNull()
                    },
                    onRenamed = { fromKey, newName ->
                        // Browsing the renamed place: keep browsing it under its new name.
                        if (placeFilter?.let(Places::key) == fromKey) placeFilter = newName
                    },
                    onBack = { backStack.removeLastOrNull() },
                )
            }
            entry<CaptureRoute> { route ->
                CaptureScreen(
                    viewModel = viewModel { CaptureViewModel(container.photos) },
                    hint = if (route.forPlacePhoto) stringResource(R.string.capture_place_hint) else null,
                    onPhotoTaken = { path ->
                        backStack.removeLastOrNull()
                        if (route.forPlacePhoto) {
                            placePhotoResult = path // back to the form, which picks it up
                        } else {
                            // Replace the camera with the form, so Back from the form returns Home.
                            backStack.add(EditRoute(photoPath = path))
                        }
                    },
                    onClose = { backStack.removeLastOrNull() },
                )
            }
            entry<EditRoute> { route ->
                // LocalContext.current is @Composable: it must be read here in the
                // entry's @Composable scope, not inside the viewModel { } factory
                // lambda (that lambda is not a @Composable context).
                val appContext = LocalContext.current.applicationContext
                EditItemScreen(
                    viewModel = viewModel {
                        EditItemViewModel(
                            repository = container.repository,
                            tagger = container.tagger,
                            photos = container.photos,
                            voiceNotes = container.voiceNotes,
                            appContext = appContext,
                            appScope = container.appScope,
                            itemId = route.itemId,
                            newPhotoPath = route.photoPath,
                        )
                    },
                    placePhotoResult = placePhotoResult,
                    onPlacePhotoConsumed = { placePhotoResult = null },
                    onTakePlacePhoto = { backStack.add(CaptureRoute(forPlacePhoto = true)) },
                    onOpenPhoto = { path, description -> backStack.add(PhotoRoute(path, description)) },
                    // Swap this form for the existing item (an unsaved new photo is discarded).
                    onOpenExisting = { id ->
                        backStack.removeLastOrNull()
                        backStack.add(EditRoute(itemId = id))
                    },
                    onDone = ::popToHome,
                    onBack = { backStack.removeLastOrNull() },
                )
            }
        },
    )
}
