package com.cvgai.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session",
    indices = [
        Index(value = ["kind", "isDeleted", "lastActivityAt"]),
        Index(value = ["updatedAt"])
    ]
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val kind: String = "WORKSPACE",
    val lastActivityAt: Long = System.currentTimeMillis(),
    val isDeleted: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "message",
    indices = [Index(value = ["sessionId", "seq"], unique = true), Index(value = ["sessionId", "createdAt"])]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val seq: Int,
    val role: String,
    val content: String,
    val status: String = "READY",
    val requestId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "provider_config")
data class ProviderConfigEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val kind: String = "OFFICIAL_API",
    val baseUrl: String = "",
    val defaultModelId: String = "",
    val authType: String = "API_KEY",
    val isEnabled: Int = 1,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debate_turn")
data class DebateTurnEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val round: Int,
    val seq: Int,
    val speaker: String,
    val content: String,
    val status: String = "READY",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "report")
data class ReportEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val version: Int = 1,
    val chief: String,
    val title: String,
    val content: String,
    val status: String = "READY",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "compare_item")
data class CompareItemEntity(
    @PrimaryKey val id: String,
    val reportId: String,
    val category: String,
    val title: String,
    val content: String,
    val confidence: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
