package com.digitalsea.ninebotprobe.data.repository

import com.digitalsea.ninebotprobe.data.model.dto.VehicleDto
import com.digitalsea.ninebotprobe.data.model.dto.VehicleUpdateRequest
import com.digitalsea.ninebotprobe.data.remote.ApiService

/** 车辆管理。api 以 lambda 提供，支持服务器地址变更后重建网络层。 */
class VehicleRepository(
    private val api: () -> ApiService,
) {
    /**
     * 修改车辆信息（名称/采集开关/采集间隔/总里程校准）。
     * 失败抛 ApiException（骑行中校准总里程会被服务端 400 拒绝）。
     */
    suspend fun update(vehicleId: String, body: VehicleUpdateRequest): VehicleDto =
        api().updateVehicle(vehicleId, body)
}
