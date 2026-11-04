package com.mavbank.platform.branches

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.domain.branches.Branch
import com.mavbank.domain.branches.BranchDirectory
import com.mavbank.domain.branches.BranchGateway
import kotlin.math.*
import java.lang.ref.WeakReference

class AndroidBranchGateway(private val context: Context, private val directory: BranchDirectory) : BranchGateway {
    private var resumedActivity: WeakReference<Activity>? = null
    init {
        (context.applicationContext as Application).registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) { resumedActivity = WeakReference(activity) }
            override fun onActivityPaused(activity: Activity) { if (resumedActivity?.get() == activity) resumedActivity = null }
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    override fun requestLocationAccess(): AppResult<Unit> {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
            return AppResult.Success(Unit)
        val activity = resumedActivity?.get() ?: return AppResult.Failure(AppError.Unavailable)
        activity.requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 31415)
        return AppResult.Success(Unit)
    }

    override suspend fun nearest(): AppResult<List<Branch>> {
        val location = try {
            val fine = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val coarse = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!fine && !coarse) null else {
                val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
            }
        } catch (_: SecurityException) { null } catch (_: Exception) { null }
        val listed = directory.list()
        if (listed is AppResult.Failure) return listed
        val branches = (listed as AppResult.Success).value
        return AppResult.Success(branches.map { branch ->
            branch.copy(distanceKm = location?.let { haversine(it.latitude, it.longitude, branch.latitude, branch.longitude) })
        }.sortedBy { it.distanceKm ?: Double.MAX_VALUE })
    }

    override fun openMap(branch: Branch): AppResult<Unit> = open("geo:${branch.latitude},${branch.longitude}?q=${branch.latitude},${branch.longitude}")
    override fun openWalkingDirections(branch: Branch): AppResult<Unit> = open(
        "https://www.google.com/maps/dir/?api=1&destination=${branch.latitude},${branch.longitude}&travelmode=walking")

    private fun open(uri: String): AppResult<Unit> = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        AppResult.Success(Unit)
    } catch (_: Exception) { AppResult.Failure(AppError.Unavailable) }

    private fun haversine(a: Double, b: Double, c: Double, d: Double): Double {
        val r = 6371.0
        val lat = Math.toRadians(c - a)
        val lon = Math.toRadians(d - b)
        val h = sin(lat / 2).pow(2) + cos(Math.toRadians(a)) * cos(Math.toRadians(c)) * sin(lon / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }
}

