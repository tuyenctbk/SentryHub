package com.tdpham.sentryhub.service

import android.app.*
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.util.*

class AppCheckService : Service() {

    private var timer: Timer? = null
    private var lastApp: String? = null
    
    companion object {
        const val CHANNEL_ID = "AppLockerServiceChannel"
        private var unlockedApp: String? = null
        private var unlockedTime: Long = 0
        private var globalPauseUntil: Long = 0

        fun setUnlocked(packageName: String) {
            unlockedApp = packageName
            unlockedTime = System.currentTimeMillis()
        }

        fun pauseProtection(minutes: Int) {
            globalPauseUntil = System.currentTimeMillis() + (minutes * 60 * 1000)
        }

        fun isProtectionPaused(): Boolean {
            return System.currentTimeMillis() < globalPauseUntil
        }

        fun getRemainingPauseTime(): Long {
            return kotlin.math.max(0L, globalPauseUntil - System.currentTimeMillis())
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Sentry Hub is active")
            .setContentText("Monitoring app launches")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }

        startMonitoring()

        return START_STICKY
    }

    private fun startMonitoring() {
        timer?.cancel()
        timer = Timer()
        timer?.schedule(object : TimerTask() {
            override fun run() {
                if (isProtectionPaused()) return

                val currentApp = getForegroundApp()
                if (currentApp != null && currentApp != lastApp) {
                    if (isPackageLocked(currentApp)) {
                        if (currentApp == unlockedApp && (System.currentTimeMillis() - unlockedTime < 5000)) {
                            // Recently unlocked, don't re-lock
                        } else {
                            launchLockScreen(currentApp)
                        }
                    }
                    lastApp = currentApp
                }
            }
        }, 0, 500)
    }

    private fun getForegroundApp(): String? {
        val usm = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        val time = System.currentTimeMillis()
        val events = usm.queryEvents(time - 1000 * 60, time)
        val event = UsageEvents.Event()
        var lastPkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastPkg = event.packageName
            }
        }
        return lastPkg
    }

    private fun isPackageLocked(packageName: String): Boolean {
        if (packageName == applicationContext.packageName) return false
        val prefs = getSharedPreferences("locked_apps", MODE_PRIVATE)
        return prefs.getBoolean(packageName, false)
    }

    private fun launchLockScreen(packageName: String) {
        val intent = Intent(this, com.tdpham.sentryhub.ui.LockerActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.putExtra("target_package", packageName)
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "App Locker Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}
