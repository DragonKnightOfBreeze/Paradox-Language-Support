package icu.windea.pls.base.io

import icu.windea.pls.core.util.io.deleteQuietly
import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.ktorm.database.Database
import java.nio.file.Path
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists

/**
 * @see ChronicleSqliteService
 * @see ChronicleSqliteServiceImpl
 */
@RunWith(JUnit4::class)
@Suppress("SqlResolve")
class ChronicleSqliteServiceTest {
    private val testDir = Path.of("build", "tmp", "base-io-sqlite-test")
    private val service = ChronicleSqliteServiceImpl()

    @After
    fun tearDown() {
        testDir.deleteQuietly(recursive = true)
    }

    @Test
    fun executeSql_path_test() {
        val dbPath = testDatabasePath("path.db")
        service.executeSql(
            dbPath,
            """
            CREATE TABLE test_table (id INTEGER PRIMARY KEY, name TEXT);
            INSERT INTO test_table (id, name) VALUES (1, 'a');
            INSERT INTO test_table (id, name) VALUES (2, 'b');
            """.trimIndent()
        )

        DriverManager.getConnection("jdbc:sqlite:$dbPath").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT name FROM test_table ORDER BY id").use { result ->
                    Assert.assertTrue(result.next())
                    Assert.assertEquals("a", result.getString(1))
                    Assert.assertTrue(result.next())
                    Assert.assertEquals("b", result.getString(1))
                    Assert.assertFalse(result.next())
                }
            }
        }
    }

    @Test
    fun executeSql_database_test() {
        val dbPath = testDatabasePath("database.db")
        val database = Database.connect("jdbc:sqlite:$dbPath")
        service.executeSql(
            database,
            """
            BEGIN TRANSACTION;
            CREATE TABLE test_table (id INTEGER PRIMARY KEY, name TEXT);
            INSERT INTO test_table (id, name) VALUES (1, 'a');
            COMMIT;
            """.trimIndent()
        )

        DriverManager.getConnection("jdbc:sqlite:$dbPath").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT COUNT(*) FROM test_table").use { result ->
                    Assert.assertTrue(result.next())
                    Assert.assertEquals(1, result.getInt(1))
                }
            }
        }
    }

    @Test
    fun executeSql_invalidSql_throwsSqlException() {
        val dbPath = testDatabasePath("invalid.db")
        Assert.assertThrows(SQLException::class.java) {
            service.executeSql(dbPath, "CREATE TABLE broken ((")
        }
    }

    private fun testDatabasePath(fileName: String): Path {
        val dir = testDir.also { it.createDirectories() }
        return dir.resolve(fileName).also { it.deleteIfExists() }
    }
}
