package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.AuthAttemptResult
import com.example.data.auth.GoogleAuthHelper
import com.example.data.repository.MufakkiratiRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainAppScaffold
import com.example.ui.theme.MufakkiratiTheme
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }
            val context = LocalContext.current
            val scope = rememberCoroutineScope()

            val auth = remember { Firebase.auth }
            var currentUser by remember { mutableStateOf(auth.currentUser) }
            var authLoading by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }
            var silentAttempted by rememberSaveable { mutableStateOf(false) }

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose {
                    auth.removeAuthStateListener(listener)
                }
            }

            // One-time silent sign-in attempt on cold start if signed out
            LaunchedEffect(Unit) {
                if (currentUser == null && !silentAttempted) {
                    silentAttempted = true
                    val user = GoogleAuthHelper.trySilentSignIn(context)
                    if (user != null) {
                        currentUser = user
                    }
                }
            }

            val repository = remember {
                val dbId = context.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                MufakkiratiRepository(db)
            }

            MufakkiratiTheme(darkTheme = isDarkTheme) {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        isLoading = authLoading,
                        errorMessage = authError,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { isDarkTheme = !isDarkTheme },
                        onGoogleSignInClick = {
                            if (!authLoading) {
                                authLoading = true
                                authError = null
                                scope.launch {
                                    when (val result = GoogleAuthHelper.signInInteractive(context)) {
                                        is AuthAttemptResult.Success -> {
                                            currentUser = result.user
                                            authError = null
                                        }
                                        AuthAttemptResult.Cancelled -> {
                                            authError = null
                                        }
                                        AuthAttemptResult.NoCredential -> {
                                            authError = context.getString(R.string.auth_error_no_account)
                                        }
                                        is AuthAttemptResult.Failure -> {
                                            authError = result.message
                                        }
                                    }
                                    authLoading = false
                                }
                            }
                        }
                    )
                } else {
                    key(user.uid) {
                        val mainViewModel: MainViewModel = viewModel(
                            key = user.uid,
                            factory = viewModelFactory {
                                initializer {
                                    MainViewModel(
                                        userId = user.uid,
                                        repository = repository
                                    )
                                }
                            }
                        )
                        MainAppScaffold(
                            user = user,
                            viewModel = mainViewModel,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { isDarkTheme = !isDarkTheme },
                            onSignOutClick = {
                                scope.launch {
                                    GoogleAuthHelper.signOut(context)
                                    currentUser = null
                                    authError = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
