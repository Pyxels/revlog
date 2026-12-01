package de.revlog.app.data

/** Everything the database holds, as exported and imported. Lists are ordered by id. */
data class AllData(
    val vehicles: List<Vehicle>,
    val odometerReadings: List<OdometerReading>,
    val serviceTasks: List<ServiceTask>,
    val serviceEntries: List<ServiceEntry>,
    val serviceEntryTasks: List<ServiceEntryTask>,
    val fuelEntries: List<FuelEntry>,
    val expenses: List<Expense>,
)
