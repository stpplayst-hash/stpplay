package com.stpplay.android.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate12To13_keepsRemindersAndAllowsSameProgramInTwoProfiles() {
        helper.createDatabase(dbName, 12).apply {
            execSQL(
                "INSERT INTO reminders (streamId, title, startTimestamp, profileId) " +
                    "VALUES ('101', 'Jornal', 1700000000000, 'perfil-a')"
            )
            close()
        }

        // Valida que o esquema resultante é exatamente o que o Room espera na v13
        helper.runMigrationsAndValidate(dbName, 13, true, MIGRATION_12_13).apply {
            query("SELECT profileId FROM reminders WHERE streamId = '101'").use { c ->
                assertEquals(1, c.count)
                c.moveToFirst()
                assertEquals("perfil-a", c.getString(0))
            }
            close()
        }

        // Com a chave nova, outro perfil pode lembrar o mesmo programa sem sobrescrever o primeiro
        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
            dbName
        ).addMigrations(*ALL_MIGRATIONS).build()

        runBlocking {
            val dao = db.reminderDao()
            dao.insertReminder(ReminderEntity("101", "Jornal", 1700000000000, "perfil-b"))
            assertTrue(dao.hasReminder("101", 1700000000000, "perfil-a"))
            assertTrue(dao.hasReminder("101", 1700000000000, "perfil-b"))
        }
        db.close()
    }

    @Test
    fun migrate13To14_dropsSearchTableAndKeepsData() {
        helper.createDatabase(dbName, 13).apply {
            execSQL("INSERT INTO channels_fts (streamId, name) VALUES ('1', 'Globo')")
            execSQL("INSERT INTO profiles (id, name, iconResId, isKids) VALUES ('p1', 'Ana', 2, 0)")
            execSQL("INSERT INTO favorites (streamId, profileId) VALUES ('1', 'p1')")
            close()
        }

        // Esquema resultante = o que o Room espera na v14 (sem a tabela FTS)
        helper.runMigrationsAndValidate(dbName, 14, true, MIGRATION_13_14).apply {
            query("SELECT name FROM sqlite_master WHERE name LIKE 'channels_fts%'").use { c ->
                assertEquals(0, c.count)
            }
            query("SELECT name FROM profiles WHERE id = 'p1'").use { c -> assertEquals(1, c.count) }
            query("SELECT * FROM favorites WHERE profileId = 'p1'").use { c -> assertEquals(1, c.count) }
            close()
        }
    }
}
