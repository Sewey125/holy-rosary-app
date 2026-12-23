package com.holyrosary.app

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Pure-Kotlin merge helpers + Firebase Auth (Google Sign-In) & Cloud Firestore sync.
 * Keeps PrayerLog, in-progress RosaryProgress, and Settings backed up per Google account
 * across APK updates, reinstalls, and new devices.
 */
object CloudSync {

    private const val COLLECTION_USERS = "users"

    /**
     * Merges local and cloud completed Rosaries without losing entries or duplicating
     * identical ones on repeated syncs (takes the max count per (day, set, hailMarys)).
     */
    fun mergePrayerEntries(local: List<PrayedRosary>, cloud: List<PrayedRosary>): List<PrayedRosary> {
        if (cloud.isEmpty()) return local
        if (local.isEmpty()) return cloud
        val localCounts = local.groupingBy { it }.eachCount()
        val cloudCounts = cloud.groupingBy { it }.eachCount()
        val keys = (localCounts.keys + cloudCounts.keys).distinct()
        return buildList {
            for (entry in keys) {
                val count = maxOf(localCounts[entry] ?: 0, cloudCounts[entry] ?: 0)
                repeat(count) { add(entry) }
            }
        }.sortedBy { it.day }
    }

    /** Picks the newer resumable Rosary session between local and cloud. */
    fun chooseNewerProgress(local: SavedRosary?, cloud: SavedRosary?): SavedRosary? {
        val validLocal = local?.takeIf { RosaryProgress.isResumable(it) }
        val validCloud = cloud?.takeIf { RosaryProgress.isResumable(it) }
        return when {
            validLocal == null -> validCloud
            validCloud == null -> validLocal
            validCloud.updatedAt > validLocal.updatedAt -> validCloud
            else -> validLocal
        }
    }

    private fun isFirebaseReady(context: Context): Boolean = runCatching {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
            FirebaseApp.initializeApp(context.applicationContext) != null
        } else {
            true
        }
    }.getOrDefault(false)

    fun currentUser(context: Context): FirebaseUser? {
        if (!isFirebaseReady(context)) return null
        return runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
    }

    fun googleSignInClient(context: Context): GoogleSignInClient {
        val webClientId = context.getString(R.string.default_web_client_id)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun handleSignInResult(
        context: Context,
        data: Intent?,
        onComplete: (Result<FirebaseUser>) -> Unit,
    ) {
        val app = context.applicationContext
        if (!isFirebaseReady(app)) {
            onComplete(Result.failure(IllegalStateException("Firebase is not initialized")))
            return
        }
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                .getResult(ApiException::class.java)
            val idToken = account.idToken
                ?: return onComplete(Result.failure(IllegalStateException("Missing Google ID token")))
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user == null) {
                        onComplete(Result.failure(IllegalStateException("Sign-in succeeded without user")))
                    } else {
                        sync(app) { onComplete(Result.success(user)) }
                    }
                }
                .addOnFailureListener { e -> onComplete(Result.failure(e)) }
        } catch (e: ApiException) {
            onComplete(Result.failure(e))
        } catch (t: Throwable) {
            onComplete(Result.failure(t))
        }
    }

    fun signOut(context: Context, onDone: () -> Unit = {}) {
        val app = context.applicationContext
        runCatching { FirebaseAuth.getInstance().signOut() }
        runCatching {
            googleSignInClient(app).signOut().addOnCompleteListener { onDone() }
        }.onFailure { onDone() }
    }

    /** Pushes the current local state to Firestore if a user is signed in. */
    fun pushIfSignedIn(context: Context) {
        val app = context.applicationContext
        val user = currentUser(app) ?: return
        val db = runCatching { FirebaseFirestore.getInstance() }.getOrNull() ?: return
        val saved = RosaryProgress.load(app)
        val savedBible = BibleProgress.load(app)
        val payload = hashMapOf<String, Any>(
            "prayerLogJson" to PrayerLog.toJson(PrayerLog.load(app)),
            "rosaryProgressJson" to (saved?.let { RosaryProgress.toJson(it) } ?: ""),
            "bibleProgressJson" to (savedBible?.let { BibleProgress.toJson(it) } ?: ""),
            "lang" to Settings.lang(app).name,
            "akhanda" to Settings.akhanda(app),
            "syroMalabar" to Settings.syroMalabar(app),
            "updatedAt" to System.currentTimeMillis(),
        )
        db.collection(COLLECTION_USERS).document(user.uid).set(payload)
    }

    /** Two-way sync: pulls cloud state, merges with local, saves locally, and pushes merged result. */
    fun sync(context: Context, onComplete: (Result<Unit>) -> Unit = {}) {
        val app = context.applicationContext
        val user = currentUser(app)
        if (user == null) {
            onComplete(Result.failure(IllegalStateException("Not signed in")))
            return
        }
        val db = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
        if (db == null) {
            onComplete(Result.failure(IllegalStateException("Firestore unavailable")))
            return
        }
        db.collection(COLLECTION_USERS).document(user.uid).get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val cloudEntries = PrayerLog.fromJson(doc.getString("prayerLogJson"))
                    val mergedEntries = mergePrayerEntries(PrayerLog.load(app), cloudEntries)
                    PrayerLog.replaceAllWithoutSync(app, mergedEntries)

                    val cloudProgress = RosaryProgress.fromJson(doc.getString("rosaryProgressJson"))
                    val mergedProgress = chooseNewerProgress(RosaryProgress.load(app), cloudProgress)
                    RosaryProgress.replaceWithoutSync(app, mergedProgress)

                    val cloudBible = BibleProgress.fromJson(doc.getString("bibleProgressJson"))
                    val mergedBible = BibleProgress.chooseNewer(BibleProgress.load(app), cloudBible)
                    BibleProgress.replaceWithoutSync(app, mergedBible)

                    // Only restore settings if local hasn't been customized yet or cloud is newer
                    if (PrayerLog.load(app) == cloudEntries) {
                        doc.getString("lang")?.let { name ->
                            Lang.values().firstOrNull { it.name == name }?.let { Settings.setLangWithoutSync(app, it) }
                        }
                        doc.getBoolean("akhanda")?.let { Settings.setAkhandaWithoutSync(app, it) }
                        doc.getBoolean("syroMalabar")?.let { Settings.setSyroMalabarWithoutSync(app, it) }
                    }
                }
                pushIfSignedIn(app)
                onComplete(Result.success(Unit))
            }
            .addOnFailureListener { e -> onComplete(Result.failure(e)) }
    }
}
