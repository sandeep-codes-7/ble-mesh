package com.meshlink.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.meshlink.app.ui.screens.DiagnosticsScreen
import com.meshlink.app.ui.screens.EntryScreen
import com.meshlink.app.ui.screens.PeersScreen
import com.meshlink.app.ui.screens.SosChatScreen

private object Routes {
    const val ENTRY = "entry"
    const val SOS_CHAT = "sos_chat"
    const val PEERS = "peers"
    const val DIAGNOSTICS = "diagnostics"
}

@Composable
fun MeshLinkApp(viewModel: MeshViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()

    val blePermissions = remember { requiredBlePermissions() }
    val locationPermissions = remember {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    var hasBlePermissions by remember {
        mutableStateOf(checkPermissions(context, blePermissions))
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasBlePermissions = results.values.all { it }
        if (hasBlePermissions) {
            viewModel.startMesh()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasLocationPermission = results.values.any { it }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val profile by viewModel.userProfile.collectAsState()
    val isProfileLoaded by viewModel.isProfileLoaded.collectAsState()
    val engineState by viewModel.engineState.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val peers by viewModel.peers.collectAsState()
    val diagnostics by viewModel.diagnostics.collectAsState()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = isProfileLoaded && currentRoute in listOf(Routes.SOS_CHAT, Routes.PEERS, Routes.DIAGNOSTICS)

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.SOS_CHAT,
                        onClick = {
                            navController.navigate(Routes.SOS_CHAT) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Sos, contentDescription = "SOS Chat") },
                        label = { Text("SOS Chat") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PEERS,
                        onClick = {
                            navController.navigate(Routes.PEERS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Hub, contentDescription = "Peers") },
                        label = { Text("Peers (${peers.size})") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.DIAGNOSTICS,
                        onClick = {
                            navController.navigate(Routes.DIAGNOSTICS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Memory, contentDescription = "Profile & Lab") },
                        label = { Text("Profile & Lab") }
                    )
                }
            }
        }
    ) { innerPadding ->
        if (!isProfileLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        NavHost(
            navController = navController,
            startDestination = if (profile.isConfigured) Routes.SOS_CHAT else Routes.ENTRY,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.ENTRY) {
                EntryScreen(
                    nodeId = profile.nodeId,
                    initialUsername = profile.username,
                    initialLat = profile.latitude,
                    initialLon = profile.longitude,
                    hasLocationPermission = hasLocationPermission,
                    onRequestLocationPermission = { locationPermissionLauncher.launch(locationPermissions) },
                    onEnterSosChat = { username, lat, lon ->
                        viewModel.saveProfile(username, lat, lon)
                        navController.navigate(Routes.SOS_CHAT) {
                            popUpTo(Routes.ENTRY) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.SOS_CHAT) {
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val notifGranted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!notifGranted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                SosChatScreen(
                    profile = profile,
                    engineState = engineState,
                    peerCount = peers.size,
                    messages = messages,
                    hasBlePermissions = hasBlePermissions,
                    onRequestPermissions = { blePermissionLauncher.launch(blePermissions) },
                    onToggleMesh = { viewModel.toggleMesh() },
                    onSendSosBeacon = { viewModel.sendSosBeacon() },
                    onSendMessage = { body -> viewModel.sendMessage(body) }
                )
            }

            composable(Routes.PEERS) {
                PeersScreen(
                    peers = peers,
                    engineState = engineState,
                    hasBlePermissions = hasBlePermissions,
                    onRequestPermissions = { blePermissionLauncher.launch(blePermissions) },
                    onStartMesh = { viewModel.startMesh() }
                )
            }

            composable(Routes.DIAGNOSTICS) {
                DiagnosticsScreen(
                    profile = profile,
                    diagnostics = diagnostics,
                    hasBlePermissions = hasBlePermissions,
                    onRequestPermissions = { blePermissionLauncher.launch(blePermissions) },
                    onToggleMesh = { viewModel.toggleMesh() },
                    onSaveProfile = { username, lat, lon ->
                        viewModel.saveProfile(username, lat, lon)
                    }
                )
            }
        }
    }
}

private fun requiredBlePermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}.toTypedArray()

private fun checkPermissions(context: Context, permissions: Array<String>): Boolean =
    permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
