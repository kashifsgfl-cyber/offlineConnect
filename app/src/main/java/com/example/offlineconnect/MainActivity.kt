package com.example.offlineconnect

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.offlineconnect.data.model.ChatMessage
import com.example.offlineconnect.data.model.PeerDevice
import com.example.offlineconnect.network.NearbyManager

class MainActivity : ComponentActivity() {
    private lateinit var nearbyManager: NearbyManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nearbyManager = NearbyManager(applicationContext)

        setContent {
            MaterialTheme {
                OfflineConnectApp(nearbyManager)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        nearbyManager.stopAll()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineConnectApp(nearbyManager: NearbyManager) {
    val devices by nearbyManager.discoveredDevices.collectAsState()
    val messages by nearbyManager.messages.collectAsState()
    var activeChatDevice by remember { mutableStateOf<PeerDevice?>(null) }
    var isScanning by remember { mutableStateOf(false) }

    val permissionsToRequest = remember {
        mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.all { it }) {
            nearbyManager.startMeshNode("Phone_${Build.MODEL}")
            isScanning = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = activeChatDevice?.name ?: "Offline Connect",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF075E54))
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (activeChatDevice == null) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Button(
                        onClick = { permissionLauncher.launch(permissionsToRequest) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366))
                    ) {
                        Icon(Icons.Default.BluetoothSearching, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isScanning) "Scanning Nearby Mobiles..." else "Start Offline Radar")
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Nearby Devices (${devices.size})", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))

                    LazyColumn {
                        items(devices) { device ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clickable {
                                        if (!device.isConnected) {
                                            nearbyManager.connectToDevice(device.endpointId)
                                        }
                                        activeChatDevice = device
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(device.name, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (device.isConnected) "Connected" else "Tap to Connect",
                                        color = if (device.isConnected) Color(0xFF128C7E) else Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                ChatScreen(
                    messages = messages,
                    onSend = { text ->
                        nearbyManager.sendTextMessage(activeChatDevice!!.endpointId, text)
                    },
                    onBack = { activeChatDevice = null }
                )
            }
        }
    }
}

@Composable
fun ChatScreen(messages: List<ChatMessage>, onSend: (String) -> Unit, onBack: () -> Unit) {
    var inputText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFECE5DD))) {
        TextButton(onClick = onBack) { Text("← Back to Nearby Devices") }

        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isMine) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        color = if (msg.isMine) Color(0xFFDCF8C6) else Color.White,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 1.dp
                    ) {
                        Text(
                            text = msg.text,
                            modifier = Modifier.padding(12.dp),
                            color = Color.Black
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type offline message...") }
            )
            IconButton(onClick = {
                if (inputText.isNotBlank()) {
                    onSend(inputText)
                    inputText = ""
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color(0xFF075E54))
            }
        }
    }
}
