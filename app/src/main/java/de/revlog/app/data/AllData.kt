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
    /** Without their tracks, which go through the export one ride at a time. */
    val rides: List<Ride> = emptyList(),
    /** By vehicle id; without their previous spots, which are not exported. */
    val parkedSpots: List<ParkedSpot> = emptyList(),
    val rideTriggers: List<RideTrigger> = emptyList(),
)

/** The files the records point to: vehicle photos and attachments. */
fun AllData.fileNames(): Set<String> = (vehicles.mapNotNull { it.photoFile } + attachments.map { it.file }).toSet()

/** [this] with every file name replaced by its entry in [names]. */
fun AllData.withFileNames(names: Map<String, String>): AllData =
    copy(
        vehicles = vehicles.map { vehicle -> vehicle.copy(photoFile = vehicle.photoFile?.let(names::getValue)) },
        attachments = attachments.map { it.copy(file = names.getValue(it.file)) },
    )

/**
 * [this] without the records whose file is not in [present]: attachments are dropped, vehicle photos cleared. An
 * export uses it, so a file lost (e.g. deleted by hand or by a storage error) cannot make it unimportable.
 */
fun AllData.withoutMissingFiles(present: Set<String>): AllData =
    copy(
        vehicles =
            vehicles.map {
                if (it.photoFile == null ||
                    it.photoFile in present
                ) {
                    it
                } else {
                    it.copy(photoFile = null)
                }
            },
        attachments = attachments.filter { it.file in present },
    )
