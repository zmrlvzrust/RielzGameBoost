package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RielzDao {
    // 1. game_profiles
    @Query("SELECT * FROM game_profiles ORDER BY lastPlayedAt DESC, label ASC")
    fun observeGameProfiles(): Flow<List<GameProfileEntity>>

    @Query("SELECT * FROM game_profiles WHERE packageName = :pkg LIMIT 1")
    suspend fun getGameProfile(pkg: String): GameProfileEntity?

    @Query("SELECT * FROM game_profiles")
    suspend fun getAllGameProfilesOnce(): List<GameProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGameProfile(profile: GameProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGameProfiles(profiles: List<GameProfileEntity>)

    @Query("DELETE FROM game_profiles WHERE packageName = :pkg")
    suspend fun deleteGameProfile(pkg: String)

    // 2. protected_apps
    @Query("SELECT * FROM protected_apps ORDER BY isSystemLocked DESC, label ASC")
    fun observeProtectedApps(): Flow<List<ProtectedAppEntity>>

    @Query("SELECT packageName FROM protected_apps")
    suspend fun getProtectedPackageNamesOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProtectedApp(app: ProtectedAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProtectedAppsIgnore(apps: List<ProtectedAppEntity>)

    @Query("DELETE FROM protected_apps WHERE packageName = :pkg AND isSystemLocked = 0")
    suspend fun deleteUserProtectedApp(pkg: String)

    // 3. frozen_apps
    @Query("SELECT * FROM frozen_apps ORDER BY frozenAt DESC")
    fun observeFrozenApps(): Flow<List<FrozenAppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFrozenApp(app: FrozenAppEntity)

    @Query("DELETE FROM frozen_apps WHERE packageName = :pkg")
    suspend fun deleteFrozenApp(pkg: String)

    // 4. gaming_sessions
    @Query("SELECT * FROM gaming_sessions ORDER BY endedAt DESC LIMIT 50")
    fun observeGamingSessions(): Flow<List<GamingSessionEntity>>

    @Query("SELECT * FROM gaming_sessions WHERE packageName = :pkg AND avgFps IS NOT NULL ORDER BY endedAt DESC LIMIT 1")
    suspend fun getLastSessionWithFps(pkg: String): GamingSessionEntity?

    @Query("SELECT * FROM gaming_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): GamingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGamingSession(session: GamingSessionEntity): Long

    @Query("DELETE FROM gaming_sessions WHERE id = :id")
    suspend fun deleteGamingSession(id: Long)

    // 5. restore_snapshots
    @Query("SELECT * FROM restore_snapshots ORDER BY isRestored ASC, savedAt DESC")
    fun observeRestoreSnapshots(): Flow<List<RestoreSnapshotEntity>>

    @Query("SELECT * FROM restore_snapshots WHERE isRestored = 0 ORDER BY savedAt DESC")
    suspend fun getActiveSnapshotsOnce(): List<RestoreSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRestoreSnapshot(snapshot: RestoreSnapshotEntity)

    @Query("UPDATE restore_snapshots SET isRestored = 1 WHERE snapshotKey = :key")
    suspend fun markSnapshotRestored(key: String)

    @Query("DELETE FROM restore_snapshots WHERE snapshotKey = :key")
    suspend fun deleteSnapshot(key: String)

    @Query("DELETE FROM restore_snapshots WHERE isRestored = 1")
    suspend fun clearRestoredSnapshots()

    // 6. tweak_states
    @Query("SELECT * FROM tweak_states ORDER BY category ASC, title ASC")
    fun observeTweakStates(): Flow<List<TweakStateEntity>>

    @Query("SELECT * FROM tweak_states WHERE tweakKey = :key LIMIT 1")
    suspend fun getTweakState(key: String): TweakStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTweakState(tweak: TweakStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaultTweaksIgnore(tweaks: List<TweakStateEntity>)

    @Update
    suspend fun updateTweakState(tweak: TweakStateEntity)
}
