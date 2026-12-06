package com.telefam.company.app.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.telefam.company.app.BuildConfig

sealed class GoogleCredentialOutcome {
    data class Success(val idToken: String, val emailHint: String) : GoogleCredentialOutcome()
    data object CancelledOrUnavailable : GoogleCredentialOutcome()
    data object Error : GoogleCredentialOutcome()
}

class GoogleSignInHelper(private val context: Context) {

    suspend fun signIn(activityContext: Context): GoogleCredentialOutcome {
        val webClientId = BuildConfig.TELEFAM_GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isEmpty()) {
            return GoogleCredentialOutcome.CancelledOrUnavailable
        }

        return try {
            val credentialManager = CredentialManager.create(context)
            val option = GetSignInWithGoogleOption.Builder(webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )
            val cred = result.credential
            if (cred is CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                GoogleCredentialOutcome.Success(
                    idToken = googleCred.idToken,
                    emailHint = googleCred.id
                )
            } else {
                GoogleCredentialOutcome.Error
            }
        } catch (_: Throwable) {
            GoogleCredentialOutcome.Error
        }
    }
}
