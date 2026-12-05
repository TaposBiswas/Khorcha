package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.Account
import com.example.data.model.AppSettings
import com.example.data.model.CategoryItem
import com.example.data.model.TransactionItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        Account::class,
        TransactionItem::class,
        CategoryItem::class,
        AppSettings::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KhorchaDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: KhorchaDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): KhorchaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    KhorchaDatabase::class.java,
                    "khorcha_ledger.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .addCallback(DatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateDefaults(database)
                    }
                }
            }
        }

        suspend fun populateDefaults(database: KhorchaDatabase) {
            val catDao = database.categoryDao()
            // Clean up any existing duplicate entries
            catDao.deduplicateCategories()

            val defaultExpenses = CategoryItem.getDefaultExpenseCategories()
            for (def in defaultExpenses) {
                if (catDao.getCategoryByKindAndName(def.kind, def.name) == null) {
                    catDao.insertCategory(def)
                }
            }

            val defaultIncomes = CategoryItem.getDefaultIncomeCategories()
            for (def in defaultIncomes) {
                if (catDao.getCategoryByKindAndName(def.kind, def.name) == null) {
                    catDao.insertCategory(def)
                }
            }

            // Clean up any edge-case duplicate records
            catDao.deduplicateCategories()

            val settingsDao = database.appSettingsDao()
            if (settingsDao.getSettings() == null) {
                settingsDao.insertOrUpdate(AppSettings())
            }
        }
    }
}
