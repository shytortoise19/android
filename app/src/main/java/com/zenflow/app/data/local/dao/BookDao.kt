package com.zenflow.app.data.local.dao

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "books")
data class Book(
    @PrimaryKey val id: String,
    val title: String,
    val author: String = "",
    val page: Int = 0,
    val pages: Int = 0,
    val notes: String = "",
    val finished: Boolean = false
) {
    fun valid() = id.isNotBlank() && title.isNotBlank() && page >= 0 && pages >= 0 &&
        (pages == 0 || page <= pages)
}

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY finished, title COLLATE NOCASE")
    fun observe(): Flow<List<Book>>
    @Query("SELECT * FROM books ORDER BY id")
    suspend fun all(): List<Book>
    @Upsert suspend fun save(book: Book)
    @Query("DELETE FROM books WHERE id = :id")
    suspend fun remove(id: String)
    @Query("DELETE FROM books")
    suspend fun clear()
}
