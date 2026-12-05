package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryKind
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY orderIndex ASC, id ASC")
    fun getAllCategories(): Flow<List<CategoryItem>>

    @Query("SELECT * FROM categories WHERE kind = :kind ORDER BY orderIndex ASC, id ASC")
    fun getCategoriesByKind(kind: CategoryKind): Flow<List<CategoryItem>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesList(): List<CategoryItem>

    @Query("SELECT * FROM categories WHERE kind = :kind AND name = :name LIMIT 1")
    suspend fun getCategoryByKindAndName(kind: CategoryKind, name: String): CategoryItem?

    @Query("DELETE FROM categories WHERE id NOT IN (SELECT MIN(id) FROM categories GROUP BY kind, name)")
    suspend fun deduplicateCategories()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryItem>)

    @Update
    suspend fun updateCategory(category: CategoryItem)

    @Delete
    suspend fun deleteCategory(category: CategoryItem)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun clearAllCategories()
}
