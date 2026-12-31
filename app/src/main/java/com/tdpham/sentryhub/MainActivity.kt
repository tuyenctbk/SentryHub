package com.tdpham.sentryhub

import com.tdpham.sentryhub.review.InAppReviewAndShareManager

import androidx.activity.result.contract.ActivityResultContracts
import com.tdpham.sentryhub.update.InAppUpdateController
import com.tdpham.sentryhub.update.InAppUpdateDialogObserver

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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.tdpham.sentryhub.receiver.AdminReceiver
import com.tdpham.sentryhub.service.AppCheckService
import com.tdpham.sentryhub.ui.AppAdapter
import com.tdpham.sentryhub.ui.GalleryActivity
import com.tdpham.sentryhub.util.AnalyticsHelper
import com.tdpham.sentryhub.util.AppUtils

class MainActivity : AppCompatActivity() {
    private lateinit var inAppReviewAndShareManager: InAppReviewAndShareManager

    private lateinit var inAppUpdateController: InAppUpdateController
    private var inAppUpdateDialogObserver: InAppUpdateDialogObserver? = null

    private val inAppUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        inAppUpdateController.handleActivityResult(result.resultCode)
    }


    private lateinit var adapter: AppAdapter
    private val signInLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(Exception::class.java)
                firebaseAuthWithGoogle(account.idToken!!)
            } catch (_: Exception) {
                Toast.makeText(this, "Google Sign In Failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inAppReviewAndShareManager = InAppReviewAndShareManager(this).also {
            it.recordAppLaunch()
        }
        inAppUpdateController = InAppUpdateController(this).also {
            it.attach(inAppUpdateLauncher)
        }
        inAppUpdateDialogObserver = InAppUpdateDialogObserver(this, inAppUpdateController).also {
            it.observe()
        }
        inAppUpdateController.checkForUpdates(manual = false, autoLaunchFlow = true)
        setContentView(R.layout.activity_main)

        AnalyticsHelper.logScreenView("Main Dashboard", "MainActivity")

        setupFirebase()
        setupRecyclerView()
        checkPermissions()
        startLockerService()
        setupAds()
        
        findViewById<Button>(R.id.btnGallery).setOnClickListener {
            AnalyticsHelper.logFeatureUsage("Open Gallery")
            startActivity(Intent(this, GalleryActivity::class.java))
        }

        findViewById<Button>(R.id.btnPause).setOnClickListener {
            AnalyticsHelper.logFeatureUsage("Show Pause Dialog")
            showPauseDialog()
        }

        findViewById<android.widget.ImageButton>(R.id.btnCloudSync).setOnClickListener {
            AnalyticsHelper.logFeatureUsage("Start Google Sign In")
            startGoogleSignIn()
        }
    }

    private fun startGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken("YOUR_WEB_CLIENT_ID_FROM_FIREBASE") // IMPORTANT: This needs to be replaced
            .requestEmail()
            .build()
        val signInClient = GoogleSignIn.getClient(this, gso)
        signInLauncher.launch(signInClient.signInIntent)
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        FirebaseAuth.getInstance().currentUser?.linkWithCredential(credential)
            ?.addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    Toast.makeText(this, "Account Linked & Settings Backed Up", Toast.LENGTH_SHORT).show()
                    AnalyticsHelper.setAuthStatus("Google")
                    syncWithCloud()
                } else {
                    // If link fails (e.g. account already exists), we just sign in
                    FirebaseAuth.getInstance().signInWithCredential(credential)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Signed In with Google", Toast.LENGTH_SHORT).show()
                            AnalyticsHelper.setAuthStatus("Google")
                            syncWithCloud()
                        }
                }
            }
    }

    private fun setupFirebase() {
        // Set default user status
        AnalyticsHelper.setUserStatus("Free")

        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) {
            auth.signInAnonymously().addOnSuccessListener {
                AnalyticsHelper.setAuthStatus("Anonymous")
                syncWithCloud()
            }
        } else {
            val method = if (auth.currentUser?.isAnonymous == true) "Anonymous" else "Google"
            AnalyticsHelper.setAuthStatus(method)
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
            AnalyticsHelper.logAppLockAction(app.packageName, isLocked)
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
        val devicePolicyManager = getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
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

    private fun showPauseDialog() {
        val options = arrayOf("15 Minutes", "30 Minutes", "1 Hour", "Cancel")
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Pause Protection")
            .setItems(options) { dialog, which ->
                when (which) {
                    0 -> {
                        AppCheckService.pauseProtection(15)
                        AnalyticsHelper.logFeatureUsage("Pause Protection", "15 minutes")
                    }
                    1 -> {
                        AppCheckService.pauseProtection(30)
                        AnalyticsHelper.logFeatureUsage("Pause Protection", "30 minutes")
                    }
                    2 -> {
                        AppCheckService.pauseProtection(60)
                        AnalyticsHelper.logFeatureUsage("Pause Protection", "60 minutes")
                    }
                    else -> dialog.dismiss()
                }
                if (which != 3) {
                    Toast.makeText(this, "Protection paused for ${options[which]}", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    override fun onStart() {
        super.onStart()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onStart()
    }

    override fun onResume() {
        super.onResume()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.resumeStalledUpdateIfNeeded()
    }

    override fun onStop() {
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        inAppUpdateDialogObserver?.dismissDialog()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onDestroy()
        super.onDestroy()
    }
}
