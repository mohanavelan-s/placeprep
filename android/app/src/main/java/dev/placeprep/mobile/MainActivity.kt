package dev.placeprep.mobile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.browser.auth.AuthTabIntent
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import dev.placeprep.mobile.notification.PlacePrepNotificationManager
import dev.placeprep.mobile.ui.MobileTab
import dev.placeprep.mobile.ui.PlacePrepApp
import dev.placeprep.mobile.ui.PracticeSubTab
import dev.placeprep.mobile.ui.PlacePrepViewModel
import dev.placeprep.mobile.util.OAuthLauncher

class MainActivity : ComponentActivity() {

    private val viewModel by viewModels<PlacePrepViewModel> {
        PlacePrepViewModel.factory((application as PlacePrepApplication).repository, applicationContext)
    }

    private lateinit var authTabLauncher: ActivityResultLauncher<Intent>

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            // Update workspace once permission is decided
            viewModel.refreshWorkspace()
        }

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        authTabLauncher = AuthTabIntent.registerActivityResultLauncher(this) { result ->
            val resultUri = result.resultUri
            if (result.resultCode == AuthTabIntent.RESULT_OK && resultUri != null) {
                val token = resultUri.getQueryParameter("token")
                val code = resultUri.getQueryParameter("code")
                val state = resultUri.getQueryParameter("state")
                val oauthError = resultUri.getQueryParameter("error_description")
                    ?: resultUri.getQueryParameter("error")
                viewModel.handleOAuthCallback(code, token, state, oauthError)
            } else if (result.resultCode == AuthTabIntent.RESULT_CANCELED) {
                viewModel.clearErrorMessage()
            }
        }

        // Request notification permission on Android 13+
        checkAndRequestNotificationPermission()

        // Setup network monitoring
        setupNetworkMonitoring()

        // Handle incoming intent (deep link or notification tap)
        handleIntent(intent)

        setContent {
            PlacePrepApp(
                viewModel = viewModel,
                onLaunchGoogleAuth = {
                    OAuthLauncher.launch(
                        context = this,
                        sessionStore = (application as PlacePrepApplication).sessionStore,
                        authTabLauncher = authTabLauncher,
                    )
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        networkCallback?.let {
            connectivityManager?.unregisterNetworkCallback(it)
        }
    }

    private fun checkAndRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupNetworkMonitoring() {
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeCaps = connectivityManager?.activeNetwork?.let { connectivityManager?.getNetworkCapabilities(it) }
        val initiallyConnected = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        viewModel.setOfflineState(!initiallyConnected)

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread { viewModel.setOfflineState(false) }
            }

            override fun onLost(network: Network) {
                runOnUiThread { viewModel.setOfflineState(true) }
            }
        }

        networkCallback?.let {
            connectivityManager?.registerNetworkCallback(request, it)
        }
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        // 1. Notification Tap extras: Check EXTRA_ROUTE, route, target_route, taskId
        val extraRoute = intent.getStringExtra(PlacePrepNotificationManager.EXTRA_ROUTE)
            ?: intent.getStringExtra("route")
            ?: intent.getStringExtra("target_route")
            ?: intent.extras?.getString("route")
            ?: intent.extras?.getString("target_route")
            ?: intent.extras?.getString(PlacePrepNotificationManager.EXTRA_ROUTE)

        if (!extraRoute.isNullOrBlank()) {
            routeToTarget(extraRoute)
            return
        }

        val taskId = intent.getStringExtra(PlacePrepNotificationManager.EXTRA_TASK_ID)
            ?: intent.getStringExtra("taskId")
            ?: intent.getStringExtra("extra_task_id")
            ?: intent.extras?.getString("taskId")
            ?: intent.extras?.getString("extra_task_id")
        if (!taskId.isNullOrBlank()) {
            viewModel.navigateToRoute(MobileTab.Tasks)
            return
        }

        // 2. Deep links (placeprep:// or https://...)
        val data: Uri? = intent.data
        if (data != null) {
            val scheme = data.scheme?.lowercase()
            val host = data.host?.lowercase() ?: ""
            val path = data.path ?: ""

            if (scheme == "placeprep") {
                if (host == "oauth" || path.contains("oauth")) {
                    val token = data.getQueryParameter("token")
                    val code = data.getQueryParameter("code")
                    val state = data.getQueryParameter("state")
                    val oauthError = data.getQueryParameter("error_description")
                        ?: data.getQueryParameter("error")
                    viewModel.handleOAuthCallback(code, token, state, oauthError)
                } else {
                    routeToTarget("$host$path")
                }
            } else if (scheme == "https" || scheme == "http") {
                if (path.contains("oauth/callback")) {
                    val token = data.getQueryParameter("token")
                    val code = data.getQueryParameter("code")
                    val state = data.getQueryParameter("state")
                    val oauthError = data.getQueryParameter("error_description")
                        ?: data.getQueryParameter("error")
                    viewModel.handleOAuthCallback(code, token, state, oauthError)
                } else {
                    routeToTarget(path)
                }
            }
        }
    }

    private fun routeToTarget(route: String) {
        val clean = route.lowercase().trim().removePrefix("/")
        when {
            clean.startsWith("task") -> viewModel.navigateToRoute(MobileTab.Tasks)
            clean.startsWith("prep-architect") || clean.startsWith("architect") || clean.startsWith("curriculum") -> viewModel.navigateToRoute(MobileTab.Architect)
            clean.startsWith("assessment") -> viewModel.navigateToPractice(PracticeSubTab.Assessments)
            clean.startsWith("coding") || clean.startsWith("code") -> viewModel.navigateToPractice(PracticeSubTab.CodingLab)
            clean.startsWith("practice") || clean.startsWith("revision") -> viewModel.navigateToRoute(MobileTab.Practice)
            clean.startsWith("launchpad") || clean.startsWith("resume") || clean.startsWith("application") -> viewModel.navigateToRoute(MobileTab.Launchpad)
            clean.startsWith("interview") -> viewModel.navigateToRoute(MobileTab.Interview)
            clean.startsWith("progress") || clean.startsWith("analytic") || clean.startsWith("intelligence") -> viewModel.navigateToRoute(MobileTab.Progress)
            clean.startsWith("mentor") || clean.startsWith("coach") || clean.startsWith("ai") -> viewModel.navigateToRoute(MobileTab.Mentor)
            clean.startsWith("setting") || clean.startsWith("profile") -> viewModel.navigateToRoute(MobileTab.Settings)
            else -> viewModel.navigateToRoute(MobileTab.Dashboard)
        }
    }
}
