package com.cvgai.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM session WHERE isDeleted=0 ORDER BY lastActivityAt DESC")
    fun observeSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM session WHERE isDeleted=0")
    suspend fun allSessions(): List<SessionEntity>

    @Upsert
    suspend fun upsert(session: SessionEntity)

    @Query("UPDATE session SET title=:title, updatedAt=:now WHERE id=:id")
    suspend fun rename(id: String, title: String, now: Long)

    @Query("UPDATE session SET isDeleted=1, updatedAt=:now WHERE id=:id")
    suspend fun markDeleted(id: String, now: Long)

    @Query("DELETE FROM session WHERE id=:id")
    suspend fun delete(id: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM message WHERE sessionId=:sessionId ORDER BY seq ASC")
    suspend fun messages(sessionId: String): List<MessageEntity>

    @Upsert
    suspend fun upsert(message: MessageEntity)

    @Upsert
    suspend fun upsertAll(messages: List<MessageEntity>)

    @Query("DELETE FROM message WHERE sessionId=:sessionId")
    suspend fun deleteBySession(sessionId: String)
}

@Dao
interface ProviderConfigDao {
    @Query("SELECT * FROM provider_config ORDER BY sortOrder ASC, id ASC")
    suspend fun all(): List<ProviderConfigEntity>

    @Upsert
    suspend fun upsert(config: ProviderConfigEntity)

    @Upsert
    suspend fun upsertAll(configs: List<ProviderConfigEntity>)

    @Query("DELETE FROM provider_config WHERE id=:id")
    suspend fun delete(id: String)
}

@Dao
interface DebateTurnDao {
    @Query("SELECT * FROM debate_turn WHERE sessionId=:sessionId ORDER BY round ASC, seq ASC")
    suspend fun turns(sessionId: String): List<DebateTurnEntity>

    @Upsert
    suspend fun upsertAll(turns: List<DebateTurnEntity>)
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM report WHERE sessionId=:sessionId ORDER BY createdAt DESC")
    suspend fun reports(sessionId: String): List<ReportEntity>

    @Upsert
    suspend fun upsertAll(reports: List<ReportEntity>)
}

@Dao
interface CompareItemDao {
    @Query("SELECT * FROM compare_item WHERE reportId=:reportId ORDER BY sortOrder ASC")
    suspend fun items(reportId: String): List<CompareItemEntity>

    @Upsert
    suspend fun upsertAll(items: List<CompareItemEntity>)

    @Query("DELETE FROM compare_item WHERE reportId=:reportId")
    suspend fun deleteByReport(reportId: String)
}
