package com.mavbank.domain.branches

import com.mavbank.core.common.AppResult

data class Branch(val id: String, val name: String, val address: String, val latitude: Double, val longitude: Double, val distanceKm: Double?)

interface BranchDirectory {
    suspend fun list(): AppResult<List<Branch>>
}

interface BranchGateway {
    suspend fun nearest(): AppResult<List<Branch>>
    fun requestLocationAccess(): AppResult<Unit>
    fun openMap(branch: Branch): AppResult<Unit>
    fun openWalkingDirections(branch: Branch): AppResult<Unit>
}
