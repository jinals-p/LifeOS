package com.lifeos.data.local.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    @Throws(IOException::class)
    fun migrationAddsOptionalReminderAndKeepsExistingHabit() {
        val databaseName = "lifeos_migration_test"
        helper.createDatabase(databaseName, 1).apply {
            execSQL(
                """INSERT INTO habits (id, name, description, frequency, selectedDays, createdAt, isActive)
                    VALUES (7, 'Walk', '', 'DAILY', '', 1797206400000, 1)""".trimIndent(),
            )
            close()
        }

        helper.runMigrationsAndValidate(databaseName, 2, true, AppDatabase.MIGRATION_1_2).use { migrated ->
            migrated.query("SELECT id, preferredReminderTime FROM habits WHERE id = 7").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
                assertNull(cursor.getString(1))
            }
        }
    }
}
