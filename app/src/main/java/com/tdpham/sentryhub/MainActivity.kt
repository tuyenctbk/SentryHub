package com.tdpham.sentryhub

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.tdpham.sentryhub.receiver.AdminReceiver
import com.tdpham.sentryhub.service.AppCheckService
import com.tdpham.sentryhub.ui.AppAdapter
import com.tdpham.sentryhub.ui.GalleryActivity
import com.tdpham.sentryhub.util.AppUtils

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: AppAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        setupFirebase()
        setupRecyclerView()
        checkPermissions()
        startLockerService()
        setupAds()
        
        findViewById<Button>(R.id.btnGallery).setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
    }

    private fun setupFirebase() {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            auth.signInAnonymously().addOnSuccessListener {
                syncWithCloud()
            }
        } else {
            syncWithCloud()
        }

        val remoteConfig = FirebaseRemoteConfig.getInstance()
        val configSettings = FirebaseRemoteConfigSettings.Builder()
            .setMinimumFetchIntervalInSeconds(3600)
            .build()
        remoteConfig.setConfigSettingsAsync(configSettings)
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val profile = remoteConfig.getString("lock_profile")
                applyLockProfile(profile)
            }
        }
    }

    private fun syncWithCloud() {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val database = FirebaseDatabase.getInstance().reference.child("users").child(userId)
        val prefs = getSharedPreferences("locked_apps", MODE_PRIVATE)

        val allPrefs = prefs.all
        val cleanMap = mutableMapOf<String, Any>()
        allPrefs.forEach { (key, value) ->
            if (value != null) {
                cleanMap[key.replace(".", "_")] = value
            }
        }
        database.child("locked_apps").updateChildren(cleanMap)

        database.child("locked_apps").addValueEventListener(object : com.google.firebase.database.ValueEventListener {
            override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                val editor = prefs.edit()
                snapshot.children.forEach { child ->
                    val key = child.key?.replace("_", ".") ?: return@forEach
                    val isLocked = child.value as? Boolean ?: false
                    editor.putBoolean(key, isLocked)
                }
                editor.apply()
                // Avoid infinite loop if setupRecyclerView is called inside listener
                // Refresh list UI if needed
                refreshAppList()
            }

            override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
        })
    }

    private fun refreshAppList() {
        val apps = AppUtils.getInstalledApps(this)
        val prefs = getSharedPreferences("locked_apps", MODE_PRIVATE)
        apps.forEach { app ->
            app.isLocked = prefs.getBoolean(app.packageName, false)
        }
        adapter.updateData(apps)
    }

    private fun applyLockProfile(profileJson: String) {
        if (profileJson.isEmpty()) return
        Toast.makeText(this, "Applying Lock Profile", Toast.LENGTH_SHORT).show()
    }

    private fun setupRecyclerView() {
        val recyclerView = findViewById<RecyclerView>(R.id.appRecyclerView)
        
        val isTV = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        if (isTV) {
            recyclerView.layoutManager = GridLayoutManager(this, 2)
        } else {
            recyclerView.layoutManager = LinearLayoutManager(this)
        }
        
        val apps = AppUtils.getInstalledApps(this)
        val prefs = getSharedPreferences("locked_apps", MODE_PRIVATE)
        
        apps.forEach { app ->
            app.isLocked = prefs.getBoolean(app.packageName, false)
        }

        adapter = AppAdapter(apps) { app, isLocked ->
            prefs.edit().putBoolean(app.packageName, isLocked).apply()
            updateCloudAppStatus(app.packageName, isLocked)
        }
        recyclerView.adapter = adapter
    }

    private fun updateCloudAppStatus(packageName: String, isLocked: Boolean) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val database = FirebaseDatabase.getInstance().reference.child("users").child(userId)
        database.child("locked_apps").child(packageName.replace(".", "_")).setValue(isLocked)
    }

    private fun checkPermissions() {
        if (!hasUsageStatsPermission()) {
            Toast.makeText(this, "Please allow Usage Access", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Please allow Display over other apps", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        requestDeviceAdmin()
    }

    private fun requestDeviceAdmin() {
        val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, AdminReceiver::class.java)
        if (!devicePolicyManager.isAdminActive(adminComponent)) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Sentry Hub needs admin privileges to prevent uninstallation.")
            startActivity(intent)
        }
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun startLockerService() {
        val intent = Intent(this, AppCheckService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun setupAds() {
        val adView = findViewById<AdView>(R.id.adView)
        val adRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)
    }
}
