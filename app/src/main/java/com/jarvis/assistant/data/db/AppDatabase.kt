package com.jarvis.assistant.data.db

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes")
data class NoteEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String, val updatedAt: Long)

@Entity(tableName = "reminders")
data class ReminderEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val triggerAt: Long, val done: Boolean = false)

@Entity(tableName = "memories")
data class MemoryEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val text: String, val createdAt: Long)

@Entity(tableName = "chat_messages")
data class ChatEntity(@PrimaryKey val id: Long, val role: String, val text: String, val isError: Boolean, val createdAt: Long)

/** Only the kind of command is stored (e.g. "Open YouTube"), never contact names or message text. */
@Entity(tableName = "command_usage")
data class CommandUsage(@PrimaryKey val command: String, val uses: Int, val lastUsed: Long)

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updatedAt DESC") fun all(): Flow<List<NoteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(n: NoteEntity): Long
    @Query("DELETE FROM notes WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY done ASC, triggerAt ASC") fun all(): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders WHERE done = 0 AND triggerAt > :now") suspend fun pending(now: Long): List<ReminderEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(r: ReminderEntity): Long
    @Query("UPDATE reminders SET done = 1 WHERE id = :id") suspend fun markDone(id: Long)
    @Query("DELETE FROM reminders WHERE id = :id") suspend fun delete(id: Long)
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY createdAt DESC") fun all(): Flow<List<MemoryEntity>>
    @Query("SELECT * FROM memories ORDER BY createdAt DESC LIMIT :n") suspend fun recent(n: Int): List<MemoryEntity>
    @Query("SELECT COUNT(*) FROM memories") fun count(): Flow<Int>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(m: MemoryEntity): Long
    @Query("DELETE FROM memories WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM memories") suspend fun deleteAll()
}

@Dao
interface CommandDao {
    @Query("SELECT * FROM command_usage ORDER BY uses DESC, lastUsed DESC LIMIT :n") fun top(n: Int): Flow<List<CommandUsage>>
    @Query("SELECT * FROM command_usage ORDER BY uses DESC, lastUsed DESC LIMIT :n") suspend fun topList(n: Int): List<CommandUsage>
    @Query("SELECT * FROM command_usage WHERE command = :c") suspend fun get(c: String): CommandUsage?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: CommandUsage)
    @Query("DELETE FROM command_usage") suspend fun deleteAll()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY id DESC LIMIT :n") suspend fun recent(n: Int): List<ChatEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAll(m: List<ChatEntity>)
    @Query("DELETE FROM chat_messages") suspend fun deleteAll()
    @Query("DELETE FROM chat_messages WHERE id NOT IN (SELECT id FROM chat_messages ORDER BY id DESC LIMIT 200)") suspend fun prune()
}

@Database(
    entities = [NoteEntity::class, ReminderEntity::class, MemoryEntity::class, ChatEntity::class, CommandUsage::class],
    version = 2, exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun notes(): NoteDao
    abstract fun reminders(): ReminderDao
    abstract fun memories(): MemoryDao
    abstract fun commands(): CommandDao
    abstract fun chat(): ChatDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS memories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, text TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS chat_messages (id INTEGER PRIMARY KEY NOT NULL, role TEXT NOT NULL, text TEXT NOT NULL, isError INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS command_usage (command TEXT PRIMARY KEY NOT NULL, uses INTEGER NOT NULL, lastUsed INTEGER NOT NULL)")
            }
        }

        @Volatile private var inst: AppDatabase? = null
        fun get(ctx: Context): AppDatabase = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "jarvis.db")
                .addMigrations(MIGRATION_1_2).build().also { inst = it }
        }
    }
}
