package com.taha.himaya.guard

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.taha.himaya.R
import com.taha.himaya.core.PackageUtils
import com.taha.himaya.ui.MainActivity

/**
 * Shows a visible foreground status notification. AppOps callbacks available
 * to regular apps are UID-scoped; this service does not monitor other apps.
 */
class CameraMicGuardService : Service() {

    private var listener: AppOpsManager.OnOpActiveChangedListener? = null

    companion object {
        private const val CHANNEL_BASE = "himaya_guard_base"
        private const val CHANNEL_ALERTS = "himaya_guard_alerts"
        private const val NOTIF_BASE = 1001
        private const val NOTIF_ALERT = 1002

        fun start(context: Context) {
            val intent = Intent(context, CameraMicGuardService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CameraMicGuardService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()

        val notification = buildBaseNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIF_BASE,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_BASE, notification)
        }

        recordCoverageLimit()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            startWatchingOwnUid()
        }
    }

    private fun recordCoverageLimit() {
        GuardLog.add(
            this,
            "معلومة",
            "تطبيق عادي لا يستطيع رصد استخدام التطبيقات الأخرى للكاميرا والميكروفون؛ راجع مؤشر الخصوصية ولوحة الخصوصية في Android."
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val notice = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("حدود حماية الحساسات")
            .setContentText("الخدمة لا تراقب التطبيقات الأخرى؛ راجع مؤشر الخصوصية")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "تطبيق Android عادي لا يستطيع ضمان مراقبة استخدام التطبيقات الأخرى للكاميرا أو الميكروفون. الخدمة لا ترصد تطبيقات أخرى. راجع مؤشر الخصوصية ولوحة الخصوصية في إعدادات Android."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIF_ALERT, notice) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun startWatchingOwnUid() {
        val appOps = getSystemService(AppOpsManager::class.java) ?: return

        val newListener = AppOpsManager.OnOpActiveChangedListener { op, uid, packageName, _, active, _, _ ->
            if (active && uid == applicationInfo.uid) onSensorOn(op, uid, packageName)
        }

        runCatching {
            appOps.startWatchingActive(
                arrayOf(AppOpsManager.OPSTR_CAMERA, AppOpsManager.OPSTR_RECORD_AUDIO),
                mainExecutor,
                newListener
            )
        }.onSuccess {
            listener = newListener
        }.onFailure {
            GuardLog.add(this, "معلومة", "تعذر تسجيل إشارات هذا التطبيق؛ الخدمة لا تراقب التطبيقات الأخرى.")
        }
    }

    private fun onSensorOn(op: String, uid: Int, packageName: String?) {
        if (uid != applicationInfo.uid) return
        val pkg = packageName ?: this.packageName

        val what = if (op == AppOpsManager.OPSTR_CAMERA) "الكاميرا" else "الميكروفون"
        val label = PackageUtils.labelOf(this, pkg)

        GuardLog.add(this, what, label)
        notifyAlert(what, label)
    }

    private fun notifyAlert(what: String, label: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("نشاط مسجّل لهذا التطبيق")
            .setContentText("$what: $label — لا يرصد هذا التطبيقات الأخرى")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "أبلغ Android عن استخدام $what من هذا التطبيق. التنبيه لا يرصد التطبيقات الأخرى ولا يثبت وجود تجسس."
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()

        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIF_ALERT, notification)
        }
    }

    private fun buildBaseNotification(): Notification {
        val text = "الخدمة مفعّلة ولا تراقب استخدام التطبيقات الأخرى للكاميرا أو الميكروفون"

        return NotificationCompat.Builder(this, CHANNEL_BASE)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("خدمة Himaya مفعّلة؛ لا تراقب التطبيقات الأخرى")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    "$text. راجع مؤشر الخصوصية ولوحة الخصوصية في إعدادات Android لمراجعة استخدام التطبيقات الأخرى."
                } else text
            ))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(openAppIntent())
            .build()
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BASE,
                "حالة الحماية",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار ظاهر يوضح حدود رصد الخدمة"
                setShowBadge(false)
            }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                "إشارات الكاميرا والميكروفون",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تسجيل إشارة نظام متاحة محليًا مع توضيح حدود الرصد"
                enableVibration(true)
            }
        )
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val appOps = getSystemService(AppOpsManager::class.java)
            listener?.let { runCatching { appOps?.stopWatchingActive(it) } }
        }
        listener = null
        super.onDestroy()
    }
}
