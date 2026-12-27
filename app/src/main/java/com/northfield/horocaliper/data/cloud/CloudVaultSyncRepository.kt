package com.northfield.horocaliper.data.cloud

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.northfield.horocaliper.BuildConfig
import com.northfield.horocaliper.data.ai.CasebackProvenanceResult
import com.northfield.horocaliper.data.local.TimepieceDao
import com.northfield.horocaliper.data.local.TimepieceEntity
import com.northfield.horocaliper.data.local.TimepieceWithDrifts
import com.northfield.horocaliper.data.local.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudSyncState(
    val isFirebaseConfigured: Boolean = false,
    val signedInEmail: String? = null,
    val signedInUid: String? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val lastSyncedEpochMs: Long = 0L,
)

/**
 * Multi-tenant Identity Platform + Named Firestore sync repository.
 * Strictly optional: never blocks offline usage or cold start.
 */
class CloudVaultSyncRepository(
    private val context: Context,
    private val timepieceDao: TimepieceDao,
    private val preferencesRepository: UserPreferencesRepository,
) {
    private val _state = MutableStateFlow(CloudSyncState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    init {
        refreshSessionState()
    }

    fun refreshSessionState() {
        val firebaseReady = FirebaseApp.getApps(context).isNotEmpty()
        if (!firebaseReady) {
            _state.update {
                it.copy(isFirebaseConfigured = false, signedInEmail = null, signedInUid = null)
            }
            return
        }
        val user = getTenantAuth()?.currentUser
        _state.update {
            it.copy(
                isFirebaseConfigured = true,
                signedInEmail = user?.email,
                signedInUid = user?.uid,
            )
        }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> {
        if (FirebaseApp.getApps(context).isEmpty()) {
            val msg = "Firebase sync unavailable in unprovisioned preview build."
            _state.update { it.copy(statusMessage = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        val webClientIdRes =
            context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (webClientIdRes == 0) {
            val msg = "OAuth web client ID not bundled in this build."
            _state.update { it.copy(statusMessage = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        val webClientId = context.getString(webClientIdRes)

        _state.update { it.copy(isBusy = true, statusMessage = null) }
        return runCatching {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption =
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
            val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
            val response = credentialManager.getCredential(activity, request)
            val googleCred = GoogleIdTokenCredential.createFrom(response.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val auth = getTenantAuth() ?: error("FirebaseAuth unavailable")
            auth.signInWithCredential(firebaseCred).await()
            refreshSessionState()
            _state.update { it.copy(isBusy = false, statusMessage = "Signed in for encrypted Watch Box sync.") }
        }.onFailure { err ->
            _state.update {
                it.copy(
                    isBusy = false,
                    statusMessage = "Sign-in cancelled or unavailable: ${err.localizedMessage ?: "unknown"}",
                )
            }
        }
    }

    fun signOut() {
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            getTenantAuth()?.signOut()
        }
        _state.update {
            it.copy(
                signedInEmail = null,
                signedInUid = null,
                statusMessage = "Signed out of cloud sync; local Watch Box preserved.",
            )
        }
    }

    suspend fun syncWatchBoxNow(isPro: Boolean): Result<Int> =
        withContext(Dispatchers.IO) {
            val uid = validateSyncPreconditions(isPro) ?: return@withContext Result.failure(
                IllegalStateException(_state.value.statusMessage ?: "Sync unavailable"),
            )
            _state.update { it.copy(isBusy = true, statusMessage = "Syncing Watch Box...") }
            return@withContext runCatching {
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
                val userRoot = db.collection("users").document(uid)
                val localWatches = timepieceDao.getAllWithDriftsOnce()
                pushLocalWatchesAndPrefs(userRoot, localWatches)
                val pulled = pullRemoteTimepieces(userRoot)
                val now = System.currentTimeMillis()
                preferencesRepository.setLastSyncEpochMs(now)
                val total = localWatches.size + pulled
                _state.update {
                    it.copy(
                        isBusy = false,
                        lastSyncedEpochMs = now,
                        statusMessage =
                            "Synced $total Watch Box records to tenant ${BuildConfig.FIREBASE_TENANT_ID}.",
                    )
                }
                total
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isBusy = false,
                        statusMessage = "Sync deferred: ${err.localizedMessage ?: "check network"}",
                    )
                }
            }
        }

    private fun validateSyncPreconditions(isPro: Boolean): String? {
        if (!isPro) {
            _state.update { it.copy(statusMessage = "Multi-device Watch Box cloud sync requires HoroCaliper Pro.") }
            return null
        }
        if (FirebaseApp.getApps(context).isEmpty()) {
            _state.update { it.copy(statusMessage = "Offline mode: local Watch Box saved on device.") }
            return null
        }
        val uid = getTenantAuth()?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _state.update { it.copy(statusMessage = "Sign in with Google to sync your Watch Box.") }
            return null
        }
        return uid
    }

    private suspend fun pushLocalWatchesAndPrefs(
        userRoot: DocumentReference,
        localWatches: List<TimepieceWithDrifts>,
    ) {
        val prefs = preferencesRepository.getSnapshot()
        val timepiecesCol = userRoot.collection("records").document("timepieces").collection("items")
        val logsCol = userRoot.collection("records").document("service_logs").collection("items")

        localWatches.forEach { item ->
            val w = item.timepiece
            timepiecesCol.document(w.id).set(w.toFirestoreMap(), SetOptions.merge()).await()
            item.drifts.forEach { log ->
                logsCol.document(log.id).set(
                    mapOf(
                        "id" to log.id,
                        "timepieceId" to log.timepieceId,
                        "driftSecondsPerDay" to log.driftSecondsPerDay,
                        "positionNote" to log.positionNote,
                        "recordedAtEpochMs" to log.recordedAtEpochMs,
                    ),
                    SetOptions.merge(),
                ).await()
            }
        }

        userRoot.collection("preferences").document("settings").set(
            mapOf(
                "wristWidthMm" to prefs.wristWidthMm,
                "preferredReferenceId" to prefs.preferredReferenceId,
                "updatedAtEpochMs" to System.currentTimeMillis(),
            ),
            SetOptions.merge(),
        ).await()
    }

    private suspend fun pullRemoteTimepieces(userRoot: DocumentReference): Int {
        val timepiecesCol = userRoot.collection("records").document("timepieces").collection("items")
        val remoteSnap = timepiecesCol.get().await()
        var merged = 0
        for (doc in remoteSnap.documents) {
            val id = doc.getString("id") ?: doc.id
            val remoteUpdated = doc.getLong("updatedAtEpochMs") ?: 0L
            val existing = timepieceDao.getById(id)
            if (existing == null || remoteUpdated > existing.updatedAtEpochMs) {
                timepieceDao.upsertTimepiece(
                    TimepieceEntity(
                        id = id,
                        brand = doc.getString("brand").orEmpty(),
                        model = doc.getString("model").orEmpty(),
                        referenceNumber = doc.getString("referenceNumber").orEmpty(),
                        serialNumber = doc.getString("serialNumber").orEmpty(),
                        estimatedYear = doc.getString("estimatedYear").orEmpty(),
                        caliber = doc.getString("caliber").orEmpty(),
                        caseDiameterMm = doc.getDouble("caseDiameterMm") ?: 38.0,
                        lugToLugMm = doc.getDouble("lugToLugMm") ?: 46.0,
                        lugWidthMm = doc.getDouble("lugWidthMm") ?: 20.0,
                        thicknessMm = doc.getDouble("thicknessMm") ?: 11.0,
                        wristWidthMm = doc.getDouble("wristWidthMm") ?: 56.0,
                        hallmarkNote = doc.getString("hallmarkNote").orEmpty(),
                        beatRateVph = (doc.getLong("beatRateVph") ?: 28800L).toInt(),
                        lastServiceEpochMs = doc.getLong("lastServiceEpochMs"),
                        serviceIntervalMonths = (doc.getLong("serviceIntervalMonths") ?: 60L).toInt(),
                        aiProvenanceSummary = doc.getString("aiProvenanceSummary").orEmpty(),
                        createdAtEpochMs = existing?.createdAtEpochMs ?: remoteUpdated,
                        updatedAtEpochMs = remoteUpdated,
                    ),
                )
                merged++
            }
        }
        return merged
    }

    suspend fun saveAiHistoryRecord(result: CasebackProvenanceResult) =
        withContext(Dispatchers.IO) {
            if (FirebaseApp.getApps(context).isEmpty()) return@withContext
            val uid = getTenantAuth()?.currentUser?.uid ?: return@withContext
            runCatching {
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
                val docId = "ai_${System.currentTimeMillis()}"
                db.collection("users")
                    .document(uid)
                    .collection("ai_history")
                    .document(docId)
                    .set(
                        mapOf(
                            "suspectedMaker" to result.suspectedMaker,
                            "caliberMarking" to result.caliberMarking,
                            "hallmarkCodes" to result.hallmarkCodes,
                            "metalPurityEstimate" to result.metalPurityEstimate,
                            "serialRangeHint" to result.serialRangeHint,
                            "sourceMode" to result.sourceMode,
                            "createdAtEpochMs" to System.currentTimeMillis(),
                        ),
                    )
                    .await()
            }
        }

    private fun TimepieceEntity.toFirestoreMap(): Map<String, Any?> =
        mapOf(
            "id" to id,
            "brand" to brand,
            "model" to model,
            "referenceNumber" to referenceNumber,
            "serialNumber" to serialNumber,
            "estimatedYear" to estimatedYear,
            "caliber" to caliber,
            "caseDiameterMm" to caseDiameterMm,
            "lugToLugMm" to lugToLugMm,
            "lugWidthMm" to lugWidthMm,
            "thicknessMm" to thicknessMm,
            "wristWidthMm" to wristWidthMm,
            "hallmarkNote" to hallmarkNote,
            "beatRateVph" to beatRateVph,
            "lastServiceEpochMs" to lastServiceEpochMs,
            "serviceIntervalMonths" to serviceIntervalMonths,
            "aiProvenanceSummary" to aiProvenanceSummary,
            "updatedAtEpochMs" to updatedAtEpochMs,
        )

    private fun getTenantAuth(): FirebaseAuth? =
        runCatching {
            FirebaseAuth.getInstance().apply { setTenantId(BuildConfig.FIREBASE_TENANT_ID) }
        }.getOrNull()
}
