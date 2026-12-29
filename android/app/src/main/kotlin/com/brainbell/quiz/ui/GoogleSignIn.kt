package com.brainbell.quiz.ui

import android.app.Activity
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.brainbell.quiz.BuildConfig
import com.brainbell.quiz.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

@Composable
fun GoogleButton(vm: AuthViewModel) {
  val activity = LocalActivity.current
  val scope = rememberCoroutineScope()

  SecondaryButton("Continue with Google", icon = R.drawable.ic_google, tintIcon = false, enabled = !vm.busy) {
    vm.message = null
    if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty() || activity == null) {
      vm.message = "Google sign-in is not set up yet."
    } else {
      scope.launch {
        try {
          vm.google(googleIdToken(activity))
        } catch (e: GetCredentialCancellationException) {
          Log.i("Auth", "Google sign-in closed", e) // Google also reports some setup mistakes this way
        } catch (e: GetCredentialException) {
          Log.w("Auth", "Google sign-in failed", e)
          vm.message = "Google sign-in did not work. Please try again."
        }
      }
    }
  }
}

private suspend fun googleIdToken(activity: Activity): String {
  val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
  val credential = CredentialManager.create(activity).getCredential(activity, request).credential
  return GoogleIdTokenCredential.createFrom(credential.data).idToken
}
