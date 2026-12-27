package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.core.R as CoreR
import com.example.core.ai.AyurbotAiService
import com.example.core.ai.FirebaseAiTextProvider
import com.example.core.security.configureAppCheck
import com.example.data.model.CartItem
import com.example.data.model.PendingSignupDraft
import com.example.data.repository.AyurbotRepository
import com.example.ui.AyurbotAppShell
import com.example.ui.GuestAppShell
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.AyurbotTheme
import com.example.ui.viewmodel.AiWellnessViewModel
import com.example.ui.viewmodel.AyurbotViewModel
import com.example.ui.viewmodel.GuestStorefrontViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent, BuildConfig.DEBUG)
        enableEdgeToEdge()
        setContent {
            AyurbotTheme {
                AyurbotRoot()
            }
        }
    }
}

@Composable
private fun AyurbotRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showAuthScreen by remember { mutableStateOf(false) }
    var pendingGuestCart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var pendingGuestWishlist by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingSignupDraft by remember { mutableStateOf<PendingSignupDraft?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showAuthScreen = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val guestViewModel: GuestStorefrontViewModel = viewModel(
        key = "guest_storefront",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(CoreR.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GuestStorefrontViewModel(AyurbotRepository(db))
            }
        }
    )

    val aiWellnessViewModel: AiWellnessViewModel = viewModel(
        key = "ai_wellness",
        factory = viewModelFactory {
            initializer {
                AiWellnessViewModel(
                    aiService = AyurbotAiService(provider = FirebaseAiTextProvider())
                )
            }
        }
    )

    val user = currentUser
    if (user == null) {
        if (showAuthScreen) {
            BackHandler { showAuthScreen = false }
            AuthScreen(
                onAuthSuccess = { draft ->
                    pendingSignupDraft = draft
                    pendingGuestCart = guestViewModel.consumeGuestCart()
                    pendingGuestWishlist = guestViewModel.consumeGuestWishlist()
                    currentUser = Firebase.auth.currentUser
                    showAuthScreen = false
                }
            )
        } else {
            GuestAppShell(
                viewModel = guestViewModel,
                aiViewModel = aiWellnessViewModel,
                onRequestSignIn = { showAuthScreen = true }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            val ayurbotViewModel: AyurbotViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(CoreR.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        AyurbotViewModel(
                            repository = AyurbotRepository(db),
                            currentUserId = uid,
                            initialSignupDraft = pendingSignupDraft
                        )
                    }
                }
            )
            LaunchedEffect(pendingGuestCart) {
                if (pendingGuestCart.isNotEmpty()) {
                    ayurbotViewModel.importGuestCart(pendingGuestCart)
                    pendingGuestCart = emptyList()
                }
            }
            LaunchedEffect(pendingGuestWishlist) {
                if (pendingGuestWishlist.isNotEmpty()) {
                    ayurbotViewModel.importGuestWishlist(pendingGuestWishlist)
                    pendingGuestWishlist = emptySet()
                }
            }
            AyurbotAppShell(
                viewModel = ayurbotViewModel,
                aiViewModel = aiWellnessViewModel
            )
        }
    }
}
