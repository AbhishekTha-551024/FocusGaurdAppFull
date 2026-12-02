package com.focusguard.app.data.repository

import android.os.SystemClock
import android.util.Log
import com.focusguard.app.core.database.dao.MindfulDao
import com.focusguard.app.core.database.entity.MindfulAppEntity
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.startup.CeStorageGate
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import com.focusguard.app.feature.mindful.domain.model.MindfulAllowancePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "MindfulRepo"

@Singleton
class MindfulRepository @Inject constructor(
    private val mindfulDao: MindfulDao,
    private val ceStorageGate: CeStorageGate,
    private val prefs: FocusGuardPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ── Zero-Latency RAM Caches (<0.01ms Fast Path) ─────────────────────────
    @Volatile private var mindfulPackages: Set<String> = emptySet()
    private val breathWriteMutex = Mutex()
    private val breathSeconds = MutableStateFlow(MindfulTimingPolicy.DEFAULT_BREATH_SECONDS)
    val configuredBreathSeconds = breathSeconds.asStateFlow()

    private val activeAllowanceTokens = ConcurrentHashMap<String, Long>()

    val allMindfulApps: Flow<List<MindfulAppEntity>> = mindfulDao.getAllMindfulApps()

    init {
        scope.launch {
            ceStorageGate.awaitUnlocked()
            breathWriteMutex.withLock { breathSeconds.value = prefs.mindfulBreathSeconds.first() }
        }
        // Continuously synchronize RAM cache from Room Database in real-time
        scope.launch {
            ceStorageGate.awaitUnlocked()
            mindfulDao.getAllMindfulApps()
                .distinctUntilChanged()
                .collect { apps ->
                    mindfulPackages = apps.mapTo(mutableSetOf()) { it.packageName }
                }
        }
    }

    // ── Zero-Latency Fast Path Methods (<0.01ms for Accessibility Thread) ────

    fun isPackageMindful(packageName: String): Boolean {
        return packageName in mindfulPackages
    }

    suspend fun saveBreathSeconds(seconds: Int) = breathWriteMutex.withLock {
        prefs.setMindfulBreathSeconds(seconds)
        breathSeconds.value = seconds
    }

    /**
     * Checks if the package has an active, unexpired allowance token.
     * Automatically purges expired tokens in O(1).
     */
    fun isAllowanceActive(packageName: String): Boolean {
        val expiry = activeAllowanceTokens[packageName] ?: return false
        return if (MindfulAllowancePolicy.isActive(expiry, SystemClock.elapsedRealtime())) {
            true
        } else {
            activeAllowanceTokens.remove(packageName)
            false
        }
    }

    fun getRemainingAllowanceSeconds(packageName: String): Long {
        val expiry = activeAllowanceTokens[packageName] ?: return 0L
        return MindfulAllowancePolicy.remainingSeconds(expiry, SystemClock.elapsedRealtime())
    }

    // ── Allowance token management ────────────────────────────────────────────

    fun grantAllowance(
        packageName: String,
        durationMinutes: Int
    ) {
        val expiry = MindfulAllowancePolicy.expiryAt(SystemClock.elapsedRealtime(), durationMinutes)
        activeAllowanceTokens[packageName] = expiry
        Log.i(TAG, "Granted $durationMinutes min allowance for $packageName")
    }

    fun revokeAllowance(packageName: String) {
        activeAllowanceTokens.remove(packageName)
        Log.i(TAG, "Revoked allowance for $packageName")
    }

    suspend fun addMindfulApp(packageName: String, appName: String, defaultAllowanceMinutes: Int = 5) {
        mindfulDao.insertMindfulApp(
            MindfulAppEntity(
                packageName = packageName,
                appName = appName,
                defaultAllowanceMinutes = defaultAllowanceMinutes
            )
        )
    }

    suspend fun removeMindfulApp(packageName: String) {
        mindfulDao.deleteMindfulApp(packageName)
        activeAllowanceTokens.remove(packageName)
    }

    suspend fun updateAllowanceMinutes(packageName: String, minutes: Int) {
        mindfulDao.updateAllowanceMinutes(packageName, MindfulTimingPolicy.coerceAllowanceMinutes(minutes))
    }

}
