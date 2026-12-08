package com.andrewmetry.newspromptergemini.data

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleAuthHelper {

    const val DRIVE_SCOPE_URL = "https://www.googleapis.com/auth/drive"
    private const val OAUTH_SCOPE = "oauth2:$DRIVE_SCOPE_URL"

    fun getSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DRIVE_SCOPE_URL))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun getSignedInAccount(context: Context): GoogleSignInAccount? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null
        return if (GoogleSignIn.hasPermissions(account, Scope(DRIVE_SCOPE_URL))) {
            account
        } else {
            null
        }
    }

    fun createSignInIntent(context: Context): Intent = getSignInClient(context).signInIntent

    suspend fun signOut(context: Context) {
        runCatching { getSignInClient(context).signOut().await() }
    }

    suspend fun getAccessToken(context: Context): String? = withContext(Dispatchers.IO) {
        val account = getSignedInAccount(context)?.account ?: return@withContext null
        runCatching {
            GoogleAuthUtil.getToken(context, account, OAUTH_SCOPE)
        }.getOrNull()
    }

    suspend fun invalidateToken(context: Context, token: String) = withContext(Dispatchers.IO) {
        runCatching { GoogleAuthUtil.clearToken(context, token) }
    }
}
