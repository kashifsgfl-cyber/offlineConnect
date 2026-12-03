package com.example.offlineconnect.network

import android.content.Context
import com.example.offlineconnect.data.model.ChatMessage
import com.example.offlineconnect.data.model.PeerDevice
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.nio.charset.StandardCharsets

class NearbyManager(context: Context) {

    private val connectionsClient = Nearby.getConnectionsClient(context)
    private val serviceId = "com.example.offlineconnect.MESH_SERVICE"
    private val strategy = Strategy.P2P_CLUSTER

    private val _discoveredDevices = MutableStateFlow<List<PeerDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<PeerDevice>> = _discoveredDevices.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private var myUserName: String = "User_${(100..999).random()}"

    fun startMeshNode(userName: String) {
        myUserName = userName
        startAdvertising()
        startDiscovery()
    }

    private fun startAdvertising() {
        val options = AdvertisingOptions.Builder().setStrategy(strategy).build()
        connectionsClient.startAdvertising(
            myUserName,
            serviceId,
            connectionLifecycleCallback,
            options
        )
    }

    private fun startDiscovery() {
        val options = DiscoveryOptions.Builder().setStrategy(strategy).build()
        connectionsClient.startDiscovery(
            serviceId,
            endpointDiscoveryCallback,
            options
        )
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            _discoveredDevices.update { currentList ->
                if (currentList.none { it.endpointId == endpointId }) {
                    currentList + PeerDevice(endpointId, info.endpointName, isConnected = false)
                } else currentList
            }
        }

        override fun onEndpointLost(endpointId: String) {
            _discoveredDevices.update { list -> list.filterNot { it.endpointId == endpointId } }
        }
    }

    fun connectToDevice(endpointId: String) {
        connectionsClient.requestConnection(myUserName, endpointId, connectionLifecycleCallback)
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            connectionsClient.acceptConnection(endpointId, payloadCallback)
            _discoveredDevices.update { list ->
                if (list.none { it.endpointId == endpointId }) {
                    list + PeerDevice(endpointId, info.endpointName, isConnected = false)
                } else list
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                _discoveredDevices.update { list ->
                    list.map { if (it.endpointId == endpointId) it.copy(isConnected = true) else it }
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            _discoveredDevices.update { list ->
                list.map { if (it.endpointId == endpointId) it.copy(isConnected = false) else it }
            }
        }
    }

    fun sendTextMessage(endpointId: String, text: String) {
        val payload = Payload.fromBytes(text.toByteArray(StandardCharsets.UTF_8))
        connectionsClient.sendPayload(endpointId, payload)

        _messages.update {
            it + ChatMessage(senderName = myUserName, text = text, isMine = true)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val receivedText = String(payload.asBytes()!!, StandardCharsets.UTF_8)
                val sender = _discoveredDevices.value.find { it.endpointId == endpointId }?.name ?: "Unknown"

                _messages.update {
                    it + ChatMessage(senderName = sender, text = receivedText, isMine = false)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    fun stopAll() {
        connectionsClient.stopAdvertising()
        connectionsClient.stopDiscovery()
        connectionsClient.stopAllEndpoints()
    }
}
