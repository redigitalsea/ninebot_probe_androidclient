package com.digitalsea.ninebotprobe

import android.content.Context
import androidx.room.Room
import com.digitalsea.ninebotprobe.data.db.AppDatabase
import com.digitalsea.ninebotprobe.data.prefs.UserPrefs
import com.digitalsea.ninebotprobe.data.remote.ApiClient
import com.digitalsea.ninebotprobe.data.remote.ApiService
import com.digitalsea.ninebotprobe.data.remote.TokenHolder
import com.digitalsea.ninebotprobe.data.remote.UnauthorizedListener
import com.digitalsea.ninebotprobe.data.repository.AuthRepository
import com.digitalsea.ninebotprobe.data.repository.VehicleRepository
import com.digitalsea.ninebotprobe.sync.SyncManager
import com.digitalsea.ninebotprobe.util.RequestLimiter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * 手动 DI 根容器（轻量、无魔法）。
 * 网络层可在设置页修改服务器地址后经 [configureNetwork] 整体重建。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    // ---- 偏好 ----
    val prefs = UserPrefs(appContext)

    // ---- 本地库 ----
    val database: AppDatabase = Room.databaseBuilder(
        appContext, AppDatabase::class.java, "ninebotprobe.db",
    ).addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3).build()

    // ---- 网络（可重建）----
    @Volatile
    var baseUrl: String = ""
        private set

    val tokenHolder = TokenHolder()
    val unauthorized = UnauthorizedListener()

    @Volatile
    var api: ApiService? = null
        private set

    @Volatile
    var authRepository: AuthRepository? = null
        private set

    @Volatile
    var vehicleRepository: VehicleRepository? = null
        private set

    val json = Json { ignoreUnknownKeys = true }

    // ---- 同步引擎（应用生命周期内常驻）----
    val syncManager = SyncManager(
        container = this,
        limiter = RequestLimiter(minIntervalMs = 500L),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    )

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 配置/重建网络层；token 可为空（尚未登录）。refreshToken 用于 401 无感续期。 */
    fun configureNetwork(baseUrl: String, token: String?, refreshToken: String? = null) {
        this.baseUrl = baseUrl
        tokenHolder.token = token
        tokenHolder.refreshToken = refreshToken
        val api = ApiClient.build(
            baseUrl = baseUrl,
            tokenHolder = tokenHolder,
            onUnauthorized = { unauthorized.fire() },
            onTokenRefreshed = { _, newRefresh ->
                appScope.launch { prefs.saveRefreshToken(newRefresh) }
            },
        )
        this.api = api
        this.authRepository = AuthRepository(
            api = { api },
            prefs = prefs,
            tokenHolder = tokenHolder,
            unauthorized = unauthorized,
        )
        this.vehicleRepository = VehicleRepository(api = { api })
    }

    /** 应用尚未配置服务器地址时使用。 */
    fun requireApi(): ApiService = api ?: error("network not configured")

    fun requireAuth(): AuthRepository = authRepository ?: error("network not configured")

    fun requireVehicle(): VehicleRepository = vehicleRepository ?: error("network not configured")
}