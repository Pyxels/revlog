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
    val attachments: List<Attachment> = emptyList(),
)

/** The files the records point to: vehicle photos and attachments. */
fun AllData.fileNames(): Set<String> = (vehicles.mapNotNull { it.photoFile } + attachments.map { it.file }).toSet()

/** [this] with every file name replaced by its entry in [names]. */
fun AllData.withFileNames(names: Map<String, String>): AllData =
    copy(
        vehicles = vehicles.map { vehicle -> vehicle.copy(photoFile = vehicle.photoFile?.let(names::getValue)) },
        attachments = attachments.map { it.copy(file = names.getValue(it.file)) },
    )
