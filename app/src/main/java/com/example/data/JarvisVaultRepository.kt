package com.example.data

import com.example.data.local.CommandLogDao
import com.example.data.local.EncryptedCommandLogEntity
import com.example.data.local.EncryptedMemoryEntity
import com.example.data.local.MemoryDao
import com.example.data.local.SmartDeviceDao
import com.example.data.local.SmartHomeDeviceEntity
import com.example.security.CryptoVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class CommandLogItem(
    val id: Long,
    val command: String,
    val response: String,
    val actionSummary: String,
    val ivFingerprint: String,
    val ciphertextPreview: String,
    val isOffline: Boolean,
    val biometricVerified: Boolean,
    val timestamp: Long
)

data class SmartMemoryItem(
    val id: Long,
    val topic: String,
    val content: String,
    val category: String,
    val ivFingerprint: String,
    val createdAt: Long
)

data class SmartHomeDevice(
    val id: Long = 0,
    val name: String,
    val room: String,
    val deviceType: String,
    val endpointUrl: String,
    val httpMethod: String = "POST",
    val authHeaderName: String = "Authorization",
    val apiKey: String = "",
    val payloadOn: String = """{"state":"ON"}""",
    val payloadOff: String = """{"state":"OFF"}""",
    val isOn: Boolean = false,
    val lastStatus: String = "Ready",
    val lastTriggeredAt: Long = 0L
)

class JarvisVaultRepository(
    private val commandLogDao: CommandLogDao,
    private val memoryDao: MemoryDao,
    private val smartDeviceDao: SmartDeviceDao
) {
    val commandLogs: Flow<List<CommandLogItem>> = commandLogDao.observeLogs().map { entities ->
        entities.map { entity ->
            CommandLogItem(
                id = entity.id,
                command = CryptoVault.decrypt(entity.encryptedCommand),
                response = CryptoVault.decrypt(entity.encryptedResponse),
                actionSummary = entity.actionSummary,
                ivFingerprint = entity.ivFingerprint,
                ciphertextPreview = entity.encryptedCommand.take(26) + "…",
                isOffline = entity.isOffline,
                biometricVerified = entity.biometricVerified,
                timestamp = entity.timestamp
            )
        }
    }

    val memories: Flow<List<SmartMemoryItem>> = memoryDao.observeMemories().map { entities ->
        entities.map { entity ->
            SmartMemoryItem(
                id = entity.id,
                topic = CryptoVault.decrypt(entity.encryptedTopic),
                content = CryptoVault.decrypt(entity.encryptedContent),
                category = entity.category,
                ivFingerprint = entity.ivFingerprint,
                createdAt = entity.createdAt
            )
        }
    }

    val smartDevices: Flow<List<SmartHomeDevice>> = smartDeviceDao.observeDevices().map { entities ->
        entities.map { entity ->
            SmartHomeDevice(
                id = entity.id,
                name = entity.name,
                room = entity.room,
                deviceType = entity.deviceType,
                endpointUrl = entity.endpointUrl,
                httpMethod = entity.httpMethod,
                authHeaderName = entity.authHeaderName,
                apiKey = if (entity.encryptedApiKey.isNotBlank()) CryptoVault.decrypt(entity.encryptedApiKey) else "",
                payloadOn = entity.payloadOn,
                payloadOff = entity.payloadOff,
                isOn = entity.isOn,
                lastStatus = entity.lastStatus,
                lastTriggeredAt = entity.lastTriggeredAt
            )
        }
    }

    suspend fun logCommand(
        command: String,
        response: String,
        actionSummary: String,
        isOffline: Boolean,
        biometricVerified: Boolean
    ) = withContext(Dispatchers.IO) {
        val encCmd = CryptoVault.encrypt(command)
        val encResp = CryptoVault.encrypt(response)
        commandLogDao.insertLog(
            EncryptedCommandLogEntity(
                encryptedCommand = encCmd.ciphertextBase64,
                encryptedResponse = encResp.ciphertextBase64,
                actionSummary = actionSummary,
                ivFingerprint = encCmd.ivFingerprint,
                isOffline = isOffline,
                biometricVerified = biometricVerified
            )
        )
    }

    suspend fun deleteCommandLog(id: Long) = withContext(Dispatchers.IO) {
        commandLogDao.deleteLogById(id)
    }

    suspend fun clearAllLogs() = withContext(Dispatchers.IO) {
        commandLogDao.clearAllLogs()
    }

    suspend fun saveMemory(
        topic: String,
        content: String,
        category: String = "Personal"
    ) = withContext(Dispatchers.IO) {
        val encTopic = CryptoVault.encrypt(topic.trim())
        val encContent = CryptoVault.encrypt(content.trim())
        memoryDao.insertMemory(
            EncryptedMemoryEntity(
                encryptedTopic = encTopic.ciphertextBase64,
                encryptedContent = encContent.ciphertextBase64,
                category = category,
                ivFingerprint = encContent.ivFingerprint
            )
        )
    }

    suspend fun deleteMemory(id: Long) = withContext(Dispatchers.IO) {
        memoryDao.deleteMemoryById(id)
    }

    suspend fun clearAllMemories() = withContext(Dispatchers.IO) {
        memoryDao.clearAllMemories()
    }

    suspend fun saveSmartDevice(device: SmartHomeDevice) = withContext(Dispatchers.IO) {
        val encKey = if (device.apiKey.isNotBlank()) {
            CryptoVault.encrypt(device.apiKey.trim()).ciphertextBase64
        } else {
            ""
        }
        val entity = SmartHomeDeviceEntity(
            id = device.id,
            name = device.name.trim(),
            room = device.room.trim().ifBlank { "Main Lab" },
            deviceType = device.deviceType,
            endpointUrl = device.endpointUrl.trim(),
            httpMethod = device.httpMethod,
            authHeaderName = device.authHeaderName.trim().ifBlank { "Authorization" },
            encryptedApiKey = encKey,
            payloadOn = device.payloadOn,
            payloadOff = device.payloadOff,
            isOn = device.isOn,
            lastStatus = device.lastStatus,
            lastTriggeredAt = device.lastTriggeredAt
        )
        if (device.id == 0L) {
            smartDeviceDao.insertDevice(entity)
        } else {
            smartDeviceDao.updateDevice(entity)
        }
    }

    suspend fun deleteSmartDevice(id: Long) = withContext(Dispatchers.IO) {
        smartDeviceDao.deleteDeviceById(id)
    }
}
