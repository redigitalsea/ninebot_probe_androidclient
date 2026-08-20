package com.digitalsea.ninebotprobe.data.remote

import com.digitalsea.ninebotprobe.data.model.dto.AuthDto
import com.digitalsea.ninebotprobe.data.model.dto.CaptchaDto
import com.digitalsea.ninebotprobe.data.model.dto.DebugSnapshotDto
import com.digitalsea.ninebotprobe.data.model.dto.DebugSnapshotRequest
import com.digitalsea.ninebotprobe.data.model.dto.DeviceLoginRequest
import com.digitalsea.ninebotprobe.data.model.dto.LoginRequest
import com.digitalsea.ninebotprobe.data.model.dto.PollDto
import com.digitalsea.ninebotprobe.data.model.dto.RegisterRequest
import com.digitalsea.ninebotprobe.data.model.dto.RefreshRequest
import com.digitalsea.ninebotprobe.data.model.dto.SocRangeDto
import com.digitalsea.ninebotprobe.data.model.dto.StatusDto
import com.digitalsea.ninebotprobe.data.model.dto.VehicleDto
import com.digitalsea.ninebotprobe.data.model.dto.VehicleUpdateRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** 服务端 API。baseUrl 以 / 结尾，路径不加前导斜杠。 */
interface ApiService {

    @GET("api/auth/captcha")
    suspend fun captcha(): CaptchaDto

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthDto

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): AuthDto

    @POST("api/auth/device-login")
    suspend fun deviceLogin(@Body body: DeviceLoginRequest): AuthDto

    @POST("api/auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): AuthDto

    @GET("api/vehicles")
    suspend fun vehicles(): List<VehicleDto>

    @PUT("api/vehicles/{vehicle_id}")
    suspend fun updateVehicle(
        @Path("vehicle_id") vehicleId: String,
        @Body body: VehicleUpdateRequest,
    ): VehicleDto

    @GET("api/vehicles/{id}/status")
    suspend fun status(
        @Path("id") vehicleId: String,
        @Query("start_time") startTime: String? = null,
        @Query("end_time") endTime: String? = null,
        @Query("limit") limit: Int = 200,
        @Query("before_id") beforeId: Long? = null,
    ): List<StatusDto>

    @GET("api/vehicles/{id}/soc-range")
    suspend fun socRange(@Path("id") vehicleId: String): SocRangeDto

    @POST("api/vehicles/{id}/poll")
    suspend fun poll(@Path("id") vehicleId: String): PollDto

    @POST("api/debug/snapshot")
    suspend fun debugSnapshot(@Body body: DebugSnapshotRequest): DebugSnapshotDto
}