package io.github.chiciota.cirrus.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class CirrusDatabaseMigrationTest {

    /** Room refuses to open a migrated database whose tables differ from the exported schema. */
    @Test
    fun migrationToVersionThreeCreatesExactlyTheExportedAlertTable() {
        val executed = mutableListOf<String>()
        val database = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, arguments ->
            check(method.name == "execSQL")
            executed += arguments[0] as String
            null
        } as SupportSQLiteDatabase

        CirrusDatabase.MIGRATION_2_3.migrate(database)

        assertEquals(listOf(exportedSql(version = 3, table = "alert_feeds")), executed.map(::normalized))
    }

    private fun exportedSql(version: Int, table: String): String {
        val schema = File("schemas/${CirrusDatabase::class.java.name}/$version.json").readText()
        val entity = Json.parseToJsonElement(schema).jsonObject
            .getValue("database").jsonObject
            .getValue("entities").jsonArray
            .map { it.jsonObject }
            .single { it.getValue("tableName").jsonPrimitive.content == table }
        return normalized(
            entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table),
        )
    }

    private fun normalized(sql: String): String =
        sql.replace(Regex("\\s+"), " ").replace("( ", "(").replace(" )", ")").trim()
}
