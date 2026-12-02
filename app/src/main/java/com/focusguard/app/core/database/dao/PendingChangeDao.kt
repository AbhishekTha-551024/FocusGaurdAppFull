package com.focusguard.app.core.database.dao

import androidx.room.*
import com.focusguard.app.core.database.entity.PendingChangeEntity
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.PendingStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingChangeDao {

    @Query("SELECT * FROM pending_changes WHERE status = 'PENDING' ORDER BY requestedAt DESC")
    fun watchPendingChanges(): Flow<List<PendingChangeEntity>>

    @Query("SELECT * FROM pending_changes WHERE status = 'PENDING'")
    suspend fun getAllPending(): List<PendingChangeEntity>

    @Query("SELECT * FROM pending_changes WHERE status = 'PENDING' AND changeType = :changeType AND targetId = :targetId LIMIT 1")
    suspend fun findPendingByTarget(changeType: ChangeType, targetId: String): PendingChangeEntity?

    @Query("SELECT * FROM pending_changes WHERE status = 'PENDING' AND scheduledApplyAt IS NOT NULL AND scheduledApplyAt <= :currentTime")
    suspend fun getDuePendingChanges(currentTime: Long): List<PendingChangeEntity>

    @Query("SELECT * FROM pending_changes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PendingChangeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PendingChangeEntity): Long

    @Update
    suspend fun update(entity: PendingChangeEntity)

    @Query("DELETE FROM pending_changes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE pending_changes SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: PendingStatus)

    @Query("UPDATE pending_changes SET status = 'APPLIED' WHERE id = :id AND status = 'PENDING'")
    suspend fun claimForApply(id: Long): Int

    @Query("UPDATE pending_changes SET status = 'PENDING' WHERE id = :id AND status = 'APPLIED'")
    suspend fun unclaimPending(id: Long)

    @Query("DELETE FROM pending_changes WHERE status = 'PENDING'")
    suspend fun deleteAllPending()

    @Query("DELETE FROM pending_changes WHERE status = 'APPLIED' OR status = 'CANCELLED'")
    suspend fun deleteApplied()
}
