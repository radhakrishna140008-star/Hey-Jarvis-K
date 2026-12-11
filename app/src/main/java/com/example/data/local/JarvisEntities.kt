package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "encrypted_command_logs")
data class EncryptedCommandLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val encryptedCommand: String,
    val encryptedResponse: String,
    val actionSummary: String,
    val ivFingerprint: String,
    val isOffline: Boolean,
    val biometricVerified: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "encrypted_memories")
data class EncryptedMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val encryptedTopic: String,
    val encryptedContent: String,
    val category: String,
    val ivFingerprint: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_home_devices")
data class SmartHomeDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val room: String,
    val deviceType: String,
    val endpointUrl: String,
    val httpMethod: String,
    val authHeaderName: String,
    val encryptedApiKey: String,
    val payloadOn: String,
    val payloadOff: String,
    val isOn: Boolean = false,
    val lastStatus: String = "Ready",
    val lastTriggeredAt: Long = 0L
)
