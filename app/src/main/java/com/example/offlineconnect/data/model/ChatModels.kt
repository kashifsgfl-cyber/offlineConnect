package com.example.offlineconnect.data.model

data class PeerDevice(
    val endpointId: String,
    val name: String,
    val isConnected: Boolean = false
)

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val senderName: String,
    val text: String,
    val isMine: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
