package com.example.sellers

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.R as CoreR
import com.example.core.security.configureAppCheck
import com.example.data.model.PendingSignupDraft
import com.example.data.repository.AyurbotRepository
import com.example.sellers.BuildConfig
import com.example.sellers.ui.SellerAppShell
import com.example.sellers.viewmodel.SellersViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.AyurbotTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class SellerMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent, BuildConfig.DEBUG)
        enableEdgeToEdge()
        setContent {
            AyurbotTheme {
                AyurbotSellersRoot()
            }
        }
    }
}

@Composable
private fun AyurbotSellersRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingSignupDraft by remember { mutableStateOf<PendingSignupDraft?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            brandLabel = "AYURBOT SELLERS",
            brandName = "Ayurbot Sellers",
            heroHeadline = "Manage Your Clinic,\nMedicines & Orders",
            cardTitle = "Sign in to Ayurbot Sellers",
            cardSubtitle = "Register clinics, submit Ayurvedic formulations for approval, and fulfill buyer orders.",
            heroImageKey = "clinic",
            badgeIcon = Icons.Rounded.Storefront,
            trustPillars = listOf(
                "Moderated" to "Admin-verified catalog",
                "Dispatch" to "Courier & AWB tracking",
                "Ratings" to "Verified seller reviews"
            ),
            isSellerApp = true,
            onAuthSuccess = { draft ->
                pendingSignupDraft = draft
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val sellersViewModel: SellersViewModel = viewModel(
                key = "sellers_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(CoreR.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        SellersViewModel(
                            repository = AyurbotRepository(db),
                            currentUserId = uid,
                            initialSignupDraft = pendingSignupDraft
                        )
                    }
                }
            )
            SellerAppShell(viewModel = sellersViewModel)
        }
    }
}
