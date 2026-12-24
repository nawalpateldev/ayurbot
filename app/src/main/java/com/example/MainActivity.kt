package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.example.data.model.UserRole
import com.example.data.repository.AyurbotRepository
import com.example.ui.AyurbotAppShell
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.AyurbotTheme
import com.example.ui.viewmodel.AyurbotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    var selectedPortalRole by remember { mutableStateOf(UserRole.CUSTOMER) }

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
            selectedPortalRole = selectedPortalRole,
            onPortalRoleChange = { selectedPortalRole = it },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        // Key composition AND ViewModel by uid so signing out or switching accounts
        // disposes listeners and initializes fresh user-scoped state cleanly.
        key(uid) {
            val ayurbotViewModel: AyurbotViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        AyurbotViewModel(
                            repository = AyurbotRepository(db),
                            currentUserId = uid,
                            preferredRole = selectedPortalRole
                        )
                    }
                }
            )
            AyurbotAppShell(
                viewModel = ayurbotViewModel,
                initialPortalRole = selectedPortalRole
            )
        }
    }
}
