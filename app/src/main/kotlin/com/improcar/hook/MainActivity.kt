package com.improcar.hook

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.improcar.hook.ui.theme.HookTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MainComposition {
                googleSignIn()
            }
        }
    }


    private fun createCredentialRequest(): GetCredentialRequest {
        // Instantiate Google Sign in Request
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(baseContext.getString(R.string.default_web_client_id))
            .build()

        // Request Credential from Credential Manager API
        return GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
    }

    private suspend fun requestCredential(request: GetCredentialRequest, handleSignIn: (GetCredentialResponse) -> Unit) {
        val credentialManager = CredentialManager.create(context = this)

        try {
            val result = credentialManager.getCredential(
                request = request,
                context = this,
            )
            // Extract token and pass to Firebase
            handleSignIn(result)
        } catch (e: GetCredentialException) {
            // Handle errors (e.g., user canceled)
            Log.e(TAG, e.message, e)
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val auth = Firebase.auth
        val credential = GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Sign in success! You can now access the user info
                    val user = auth.currentUser
                    Log.d("Auth", "Welcome ${user?.displayName}")
                } else {
                    // If sign in fails, handle the error
                    Log.w("Auth", "Firebase authentication failed", task.exception)
                }
            }
    }

    fun googleSignIn() {

        val credentialRequest = createCredentialRequest()

        lifecycleScope.launch(Dispatchers.IO) {

            requestCredential(credentialRequest) {getCredentialResponse ->

                val credential = getCredentialResponse.credential
                // Check if the credential is a Google ID Token
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {

                    try {
                        // Use the helper to parse the raw data into a token object
                        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                        val idToken = googleIdTokenCredential.idToken

                        // Now authenticate with Firebase
                        firebaseAuthWithGoogle(idToken)
                    } catch (e: GoogleIdTokenParsingException) {
                        Log.e("Auth", "Received an invalid Google ID token response", e)
                    }
                } else {
                    Log.e("Auth", "Unexpected credential type")
                }

            }
        }
    }
}


@Composable
fun MainComposition(onSignInClick: () -> Unit = {}) {
    HookTheme {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->

            Box(modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
            ) {

                // Google Sign In Button using Compose
                Button(
                    onClick = onSignInClick,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(text = "Sign in with Google")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MainComposition()
}