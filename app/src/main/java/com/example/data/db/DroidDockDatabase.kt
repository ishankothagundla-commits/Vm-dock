package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ApkRecordEntity::class,
        SavedFilterEntity::class,
        IsoImageEntity::class,
        VmProfileEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DroidDockDatabase : RoomDatabase() {
    abstract fun apkRecordDao(): ApkRecordDao
    abstract fun savedFilterDao(): SavedFilterDao
    abstract fun isoImageDao(): IsoImageDao
    abstract fun vmProfileDao(): VmProfileDao

    companion object {
        @Volatile
        private var instance: DroidDockDatabase? = null

        fun getInstance(context: Context): DroidDockDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DroidDockDatabase::class.java,
                    "droiddock_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class WorkbenchRepository(
    private val apkRecordDao: ApkRecordDao,
    private val savedFilterDao: SavedFilterDao,
    private val isoImageDao: IsoImageDao,
    private val vmProfileDao: VmProfileDao
) {
    val apkRecords = apkRecordDao.observeAll()
    val savedFilters = savedFilterDao.observeAll()
    val isoImages = isoImageDao.observeAll()
    val vmProfiles = vmProfileDao.observeAll()

    suspend fun saveApkRecord(record: ApkRecordEntity) = apkRecordDao.upsert(record)
    suspend fun deleteApkRecord(packageName: String) = apkRecordDao.deleteByPackage(packageName)
    suspend fun clearApkRecords() = apkRecordDao.clearAll()

    suspend fun saveFilter(filter: SavedFilterEntity) = savedFilterDao.insert(filter)
    suspend fun deleteFilter(id: Int) = savedFilterDao.deleteById(id)

    suspend fun saveIsoImage(iso: IsoImageEntity) = isoImageDao.upsert(iso)
    suspend fun deleteIsoImage(id: String) = isoImageDao.deleteById(id)

    suspend fun saveVmProfile(profile: VmProfileEntity): Long = vmProfileDao.upsert(profile)
    suspend fun deleteVmProfile(id: Int) = vmProfileDao.deleteById(id)
}
