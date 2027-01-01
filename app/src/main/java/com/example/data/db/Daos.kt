package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ApkRecordDao {
    @Query("SELECT * FROM apk_records ORDER BY lastOpenedAt DESC")
    fun observeAll(): Flow<List<ApkRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: ApkRecordEntity)

    @Query("DELETE FROM apk_records WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM apk_records")
    suspend fun clearAll()
}

@Dao
interface SavedFilterDao {
    @Query("SELECT * FROM saved_filters ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedFilterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(filter: SavedFilterEntity)

    @Query("DELETE FROM saved_filters WHERE id = :id")
    suspend fun deleteById(id: Int)
}

@Dao
interface IsoImageDao {
    @Query("SELECT * FROM iso_images ORDER BY lastOpenedAt DESC")
    fun observeAll(): Flow<List<IsoImageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(iso: IsoImageEntity)

    @Query("DELETE FROM iso_images WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface VmProfileDao {
    @Query("SELECT * FROM vm_profiles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<VmProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: VmProfileEntity): Long

    @Query("DELETE FROM vm_profiles WHERE id = :id")
    suspend fun deleteById(id: Int)
}
