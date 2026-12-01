package de.revlog.app.data

import androidx.room.ProvidedAutoMigrationSpec
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import de.revlog.app.service.starterTasksFor

/** Version 1 to 2 adds the service log; vehicles that exist already, archived ones too, get their starter tasks. */
@ProvidedAutoMigrationSpec
class StarterTasksMigration(
    private val text: (Int) -> String,
) : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        val vehicles = mutableListOf<Pair<Long, VehicleType>>()
        connection.prepare("SELECT id, type FROM vehicle ORDER BY id").use { statement ->
            while (statement.step()) {
                vehicles += statement.getLong(0) to VehicleType.valueOf(statement.getText(1))
            }
        }
        val insert = "INSERT INTO service_task (vehicleId, name, intervalKm, intervalMonths) VALUES (?, ?, ?, ?)"
        vehicles.forEach { (id, type) ->
            starterTasksFor(id, type, text).forEach { task ->
                connection.prepare(insert).use { statement ->
                    statement.bindLong(1, task.vehicleId)
                    statement.bindText(2, task.name)
                    statement.bindIntOrNull(3, task.intervalKm)
                    statement.bindIntOrNull(4, task.intervalMonths)
                    statement.step()
                }
            }
        }
    }
}

private fun SQLiteStatement.bindIntOrNull(
    index: Int,
    value: Int?,
) = if (value == null) bindNull(index) else bindLong(index, value.toLong())
