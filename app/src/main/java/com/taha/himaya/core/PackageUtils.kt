package com.taha.himaya.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

/**
 * Small helpers around PackageManager. Everything here is read-only:
 * the app never modifies another package.
 */
object PackageUtils {

    data class InstalledApp(
        val packageName: String,
        val label: String,
        val isSystem: Boolean,
        val installer: String?,
        val hasLauncher: Boolean,
        val firstInstallTime: Long,
        val targetSdk: Int
    )

    private val storeInstallers = setOf(
        "com.android.vending",
        "com.google.android.feedback",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.galaxyapps",
        "com.sec.android.app.samsungapps",
        "com.huawei.appmarket",
        "com.xiaomi.mipicks",
        "com.amazon.venezia"
    )

    fun installedApps(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val launcherPackages = launcherPackages(pm)
        val apps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            }
        }.getOrDefault(emptyList())

        return apps.map { info ->
            val isSystem = (info.flags and (
                ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                )) != 0
            InstalledApp(
                packageName = info.packageName,
                label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.packageName),
                isSystem = isSystem,
                installer = installerOf(context, pm, info.packageName),
                hasLauncher = launcherPackages.contains(info.packageName),
                firstInstallTime = firstInstallTime(pm, info.packageName),
                targetSdk = info.targetSdkVersion
            )
        }
    }

    fun launcherPackages(pm: PackageManager): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            activities.mapNotNull { it.activityInfo?.packageName }.toSet()
        }.getOrDefault(emptySet())
    }

    @Suppress("DEPRECATION")
    fun installerOf(context: Context, pm: PackageManager, packageName: String): String? = runCatching {
        val installerPackage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            pm.getInstallerPackageName(packageName)
        }
        if (installerPackage != null) return@runCatching installerPackage
        // System apps are treated as platform-provided rather than user sideloads.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val info = pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            if ((info.flags and ApplicationInfo.FLAG_SYSTEM) != 0) context.packageName else null
        } else {
            installerPackage
        }
    }.getOrNull()

    fun firstInstallTime(pm: PackageManager, packageName: String): Long = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L)).firstInstallTime
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0).firstInstallTime
        }
    }.getOrDefault(0L)

    fun labelOf(context: Context, packageName: String): String = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getApplicationInfo(packageName, 0)
        }
        info.loadLabel(pm).toString()
    }.getOrDefault(packageName)

    fun isFromStore(installer: String?): Boolean =
        installer == "com.taha.himaya" || (installer != null && storeInstallers.contains(installer))

    fun grantedPermissions(context: Context, packageName: String): List<String> {
        val pm = context.packageManager
        return PermissionCatalog.sensitive.keys.filter { permission ->
            runCatching {
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
                }
                val requested = info.requestedPermissions.orEmpty()
                val requestedIndex = requested.indexOf(permission)
                if (requestedIndex >= 0 && info.requestedPermissionsFlags?.getOrNull(requestedIndex)
                        ?.and(android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) ==
                    android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) {
                    true
                } else if (requestedIndex >= 0) {
                    false
                } else {
                    pm.checkPermission(permission, packageName) == PackageManager.PERMISSION_GRANTED
                }
            }.getOrDefault(false)
        }
    }
}
