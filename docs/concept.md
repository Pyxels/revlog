# revlog concept

A local-only Android app to track maintenance, fuel, costs and rides for a small personal garage (currently one motorcycle and one car).

## Principles

- **Local only.** No account, no server, no sync. The manifest does not request the `INTERNET` permission.
- **Personal scope.** Built for one user and a handful of vehicles. Fixed metric units (km, litres, l/100 km), EUR, English UI; numbers and dates follow the device locale. Strings still live in resources so translation stays cheap.
- **Fast capture.** Logging a fill-up or an odometer reading takes a few seconds, one-handed, at the pump.
- **Your data is portable.** One export file contains everything, and import restores it completely.

## Features

### Vehicles
- Name, type (motorcycle, car), make/model, year, plate, VIN, purchase date and price, starting odometer, optional photo, optional front and rear tyre size (free text, "120/70 ZR17"), shown on the garage card.
- **Tracking start**: the date and odometer from which revlog tracks the vehicle (default: the day it is added, at the starting odometer). Cost per km and consumption figures count from there; totals and total cost of ownership count everything. Earlier entries can still be added and stay in the timeline. An odometer below the starting odometer warns, like any reading. A tracking start with its own odometer counts as a reading of its day (current odometer, service tasks, reading warnings, km figures) without being stored as one.
- The photo (camera or picker, one per vehicle) shows as a thumbnail on the garage card; the vehicle form sets, replaces or removes it. It is stored and exported like attachments.
- Both vehicles are assumed to be petrol/diesel. EVs are out of scope.
- A sold or replaced vehicle is archived, not deleted: it leaves the garage and stops all reminders, keeps its full history, stays in exports, and can be viewed or restored from the archived vehicles in the garage. Optional sale date and price.

### Odometer
- Every service and fuel entry carries an odometer reading.
- A one-tap "update odometer" action on the vehicle dashboard.
- Finishing a ride offers an optional odometer field, since that is a natural moment to read it off.
- The odometer is always the last real reading. There is no estimation between readings, and GPS ride distance does not change it. The dashboard shows how old the reading is. One exception: a chart may draw an estimate between readings (rides on their dates, the rest spread evenly); figures never use it.
- Each reading is checked against its neighbours by date, not against the latest one, so backdated entries work. A value that does not fit between the reading before and the reading after triggers a warning that can be confirmed (typo, replaced instrument cluster); it never blocks saving. Without an earlier reading, the starting odometer is the lower bound.
- The current odometer is the reading with the newest date (on the same date, the one saved last; the tracking start included, see Vehicles). Without readings it is the starting odometer.

### Service log and reminders
- A **service task** is a reusable thing you do to a vehicle (oil change, chain lube, brake fluid, tyres, HU/TÜV) with an optional interval by distance, by time, or both (whichever comes first).
- A **service entry** records date, odometer, the tasks performed, cost, workshop or DIY, and notes. Logging it resets the reminder of each task it contains.
- Each task shows a status: ok, due soon, overdue, with remaining km and days.
- A task is due soon when 10% of its interval is left, but at least 500 km or 30 days before it is due, and at most 25% of the interval. The margin can be overridden per task.
- Starter task templates per vehicle type (chain care for the motorcycle, etc.): every vehicle starts with them, and they can be edited or deleted. Deleting a task keeps the entries that performed it. Adding a car asks "Seasonal tyre change?" (on by default); off, for all-season tyres, leaves out the seasonal tyre change task.
- Time-based intervals are checked by a daily background job. Distance-based intervals are checked against the last real odometer reading, so they can only change status when a new reading is logged. The "due soon" margin covers the gap between readings.
- A notification is posted when a task becomes due soon or overdue, one per task; tapping it opens the vehicle's Service tab. A task that is already due when it enters the check (first run, new vehicle or task, edited interval, edited purchase date or starting odometer, restored vehicle, import) is not notified, only its later changes are. Reminder notifications can be switched off in settings.
- A parked vehicle needs no special handling: without new readings its distance-based tasks stay as they are, while time-based ones (HU, brake fluid) keep counting, which is correct.

### Fuel log
- Fill-up: date, odometer, litres, total price, full tank yes/no, optional station and note.
- Consumption is computed full-to-full, so partial fill-ups are handled correctly. A "missed a fill-up" flag excludes a gap from the stats.
- Stats tab: average and last consumption and the average price per litre per year, plus a consumption chart. These count only fill-ups from the tracking start, so the stretch across it is left out; a fill-up's own consumption (timeline, detail) still shows. A fill-up's detail shows its price per litre. Stats also chart km over the year against last year, and for All time the odometer over the vehicle's life.

### Costs
- Standalone expenses for everything that is not a service or a fill-up: date, category (insurance, tax, parts, gear, parking, other), amount and an optional note. Expenses carry no odometer reading.
- Service and fuel costs flow into the totals automatically.
- Recurring costs (insurance, tax) are entered by hand. Any expense can be duplicated with a new date in one tap; there is no automatic recurrence.
- Overview per vehicle: totals by year and category, cost per km, total cost of ownership. Cost per km = costs dated from the tracking start over the distance from its odometer to the current one (per year likewise, none for a year before it); the dashboard shows it over all years.
- Total cost of ownership = purchase price + all costs - sale price; the sale price counts only for an archived vehicle, and without a purchase price the total is all costs. An archived vehicle's history shows its total cost of ownership above its entries.

### Rides
- GPS recording of a ride or trip for a chosen vehicle: start, pause, stop. Auto-pause when standing still. One recording at a time; it starts from the overview's ride action or the Rides tab, which ask for precise location (while in use; background location only for automatic rides) and explain a refusal without blocking anything else.
- Runs as a foreground service with an ongoing notification, so it survives the screen being off. Uses the platform `LocationManager`, no Google Play Services. While Android's battery optimization applies to the app, the Rides tab, the live screen and settings show a notice that leads to the system dialog to turn it off.
- The raw points are written to a log in app storage as they come in. A recording cut off by the app being closed comes back paused on the next start and can be resumed or stopped.
- Stopping leads to the finish form: the figures, a title (defaults to time of day and date, "Morning ride, 21 Nov"), a note, the optional odometer and "Save as parked here" (on by default, shown when the ride has an accurate fix). Closing it keeps the stopped ride for later; it can also be discarded.
- Per ride: distance, duration, moving time, average and max speed, elevation gain, title and note.
- Points are recorded once per second. On save the stats are computed from the full data, then the track is simplified (points on straights dropped, corners kept, plus at least one point every 5 seconds so speed and elevation over time stay) and only the simplified track is stored.
- Distance counts the moving stretches plus the straight line across each auto-pause, so crawling in a jam counts; a manual pause adds nothing (the vehicle may have been carried). The live distance follows the same rule.
- Elevation gain is counted from smoothed elevations, leaving out fixes with poor vertical accuracy. The stored track keeps these smoothed elevations, so the elevation profile matches the gain.
- Display is **track only**: the route shape drawn on a blank canvas, no basemap, so no network is needed.
- New road: the km of a recorded ride on roads not ridden before with a vehicle of the same type (motorcycles share one road memory, cars another, archived vehicles included). Short stretches and the way back of an out-and-back count as known. Derived from the stored tracks, never stored or exported. Shown on the ride detail, in ride rows ("18 km new", from 1 km) and on the ride map.
- Ride map: a List and Map switch on the Rides tab. The map draws every recorded track of the vehicle (or of all vehicles, archived ones included) for all time or one year, added up so the roads ridden most glow brightest; north up, scale bar, pinch zoom and drag. Tapping a line selects the newest ride there with a chip that opens it; tapping again steps through the other rides on that road. Above the map: rides, distance, moving time, elevation gain, new road and roads ridden of the filter.
- GPX export per ride for viewing in other apps.
- Rides can also be entered manually (date, distance, note) when nothing was recorded.
- Ride detail: date and times, the track (north up, start and end marked, scale bar, dimmed where the road was known), below it an elevation profile and a speed graph against distance (each only with data; pauses are gaps), distance and moving time, duration, average and max speed, elevation gain, new road with its share of the distance, the odometer at the finish and the note. Track and graphs share one scrub position: dragging any of them marks the same point on all three, the graphs with a tooltip. Edit (vehicle; a recorded ride's title, note and odometer, a manual ride's date, distance and note), combine with the next ride and delete sit behind "more".
- Changing a ride's vehicle moves the ride and its odometer reading. If the ride saved the old vehicle's current parked spot, that vehicle's previous spot comes back; the new vehicle takes the ride's spot when it is newer than its own.
- Combine: a recorded ride and the next ride of the same vehicle, both recorded, become one. A sheet picks the title, the note (either or both) and the odometer from either ride; an odometer not picked is deleted. Figures add up (distance, moving time, elevation gain; max speed the larger, average recomputed), duration runs from the first start to the last end, the tracks join with the gap as a pause.

### Automatic rides
- A paired Bluetooth device (car head unit, which covers Android Auto, or a helmet intercom) can start and finish a ride without any input. Settings, Automatic rides: a switch, a checklist of what it needs (nearby devices, precise location, location all the time, notifications, battery optimization off), each with a button that fixes it, and the paired devices, each switched on or off with a vehicle or "last used vehicle".
- Connecting a device that is on starts a recording for its vehicle (an archived or missing one falls back to the last used vehicle); the ongoing notification says it is automatic and the live screen can change the vehicle. Nothing starts while a recording runs or waits to be saved (a notification leads to it instead) or an import runs; an interrupted recording of the same device resumes, unless its 5 minute wait ran out meanwhile: then it saves as below.
- Disconnecting stops listening at once and waits 5 minutes ("Keep recording" and "Save now" in the notification). Reconnecting within it continues the ride, the gap a pause. Afterwards the ride saves without the finish form: default title, no odometer, parked here from its last accurate fix. A ride under 300 m is discarded. A notification says what happened: "Ride saved" opens the ride and offers "Add odometer" (its edit). A disconnect does not stop a ride started by hand or by another device; holding stop on an automatic ride opens the finish form as usual.
- Some phone makers (Samsung, Xiaomi, OnePlus, Huawei and others) stop background apps beyond Android's battery optimization, which keeps a connect from reaching the app. On those, the checklist adds a hint to allow the app to run in the background in the maker's own settings (dontkillmyapp.com, as text).
- Ride rows and the ride detail mark an automatic ride.
- When something on the checklist is missing, a connect starts nothing and a notification leads to the checklist.

### Parked spot
- One spot per vehicle, where it was parked last: position, accuracy and time of the fix. Every save replaces it.
- Saved by finishing a ride ("Save as parked here": its last accurate fix; also an automatic ride) or with "I parked here" on the overview (with a spot saved, after a confirmation), which watches the platform `LocationManager` (fresh fixes only) and shows the best accuracy so far; only "Save spot" saves that fix, whatever its accuracy. Cancel, leaving the overview or the app stops it; after 5 minutes it stops listening and keeps the best fix to save or start again. Precise location only while in use, asked and refused as for rides. Progress and failures show in place, no toasts.
- The overview shows its age ("2 h ago"), the coordinates with their accuracy, "Open in maps" (hands a `geo:` link to another app; says so in place when none takes it), a share button and a trash button that clears it after a confirmation.
- Share hands a message to the system share sheet: "My <vehicle> is parked here (since 14:32)", the day added when not from today (weekday within a week, else the date with its year), the accuracy added when worse than 15 m, then a Google Maps link anyone can tap and the coordinates. The app itself opens no link.
- The spot remembers the ride that saved it and keeps the one it replaced, only to restore it when that ride changes vehicle; the previous spot is not exported.
- Archiving the vehicle clears it. It is in the export.

### Attachments
- Photos (camera or picker) and PDFs on service entries, fill-ups and expenses, e.g. receipts and workshop invoices.
- Stored in app-private storage under generated names, viewed in-app or opened with the system viewer. Photos are downscaled to 2048 px on the long edge and stored as JPEG (quality 85, metadata such as location dropped); PDFs are kept as they are, up to 32 MB.
- Forms end with the "add receipt" button, which offers the camera, the photo picker and a PDF picker; any number per entry. Added files show as thumbnails with a remove button; adding and removing take effect on save, closing the form discards them. A duplicated expense starts without attachments.
- Entry details show the thumbnails below the facts (nothing without any); a photo opens full screen in the app (pinch to zoom), a PDF in the system viewer.
- Deleting an entry deletes its attachments. They are in the export.

### Export and import
- Manual only, from settings. Export writes `revlog-export-YYYY-MM-DD.zip` through the system file picker: `data.json` at the root, the files of attachments and vehicle photos in `attachments/` beside it, and the track of each recorded ride as a CSV file in `tracks/`.
- `data.json` holds every record, archived vehicles included, with its original id, so links survive. App settings and the reminder notification state are not exported; the state is rebuilt silently after an import. Dates are ISO-8601, money integer cents, enums lowercase names.
- The format carries a `formatVersion`. Older versions are upgraded on import; a newer version is refused with a message.
- Import reads and checks the whole file first (version, required fields, ids, links, and that every file the data names is in `attachments/` or `tracks/` and of its type). A broken file is refused and nothing changes. A valid one shows a summary (export date, counts per kind), and after an explicit confirmation replaces all app data in one transaction. The app then shows the first vehicle of the imported garage.
- Import is refused while a ride is recorded or waits to be saved, and no ride starts while an import runs. A finished ride whose vehicle is gone is not saved; its recording stays.
- The app is left out of Android cloud backup; the export is the backup. Device-to-device transfer to a new phone copies all data.

### What's new
- `WHATS-NEW.md` holds a few plain notes per version in the user's words (format rules in its preamble). The build bundles it into the APK, and the GitHub release's text is the version's section.
- After an update the overview shows a "What's new" card with the notes of every version since the last one seen, newest first; OK puts it away for good. A fresh install counts its version as seen. The last seen version is an app setting: not exported, and an import leaves it.
- Settings, About shows the app version and every version's notes, newest first.

### Feedback mode
- A switch in Settings, off by default. While on, every screen's header has a Feedback button as its last button on the right (never beside the back arrow).
- The tap takes a picture of the app's own window at that moment (no permission, nothing outside the app), then a sheet asks for the kind (bug, idea, other), the words and whether to include the picture (on). "Mark up the picture" opens it full screen: a finger draws in the markup ink, with Undo, Clear, Cancel and Done. Back or a tap outside hides the sheet and keeps what was entered; Cancel or Save clears it, and the next tap takes a new picture. A hidden sheet's unsaved report is lost when the app is closed.
- A report keeps the kind, the words, the screen, the last 50 screen changes and actions (tabs, data changes by table, app shown or hidden; never anything typed), the app and Android version, the device, the screen size, the time, and the picture as taken plus the marked one. No copy of the data.
- Reports live in app-private storage apart from the data: not exported, and an import leaves them. Settings, Feedback, Reports lists them newest first (picture, time, kind and screen, start of the words); a report's page changes its words and marks or deletes it. "Save all" writes one zip through the system file picker (`reports.json` and the pictures), "Delete all" asks inline first.

## Screens

The app opens directly on the dashboard of the vehicle used last; with an empty garage it opens on the garage. Tapping the vehicle name in the header opens the vehicle switcher (the garage): a card per vehicle with odometer, tyre sizes and most urgent reminder, plus adding a vehicle and settings.

Each vehicle has five bottom tabs:

1. **Overview**: the dashboard. Odometer with quick update, quick actions (add fuel, add service, add expense, start ride), the parked spot (or "I parked here"), due and upcoming tasks, key figures.
2. **Timeline**: all entries of the vehicle in one chronological list, filterable by kind (fuel, service, expense, ride). Manual odometer readings appear under "all" only and open for edit or delete.
3. **Service**: task list with status and intervals, most urgent first.
4. **Stats**: consumption and cost figures together, per year. Totals, cost per km (from the tracking start), and three charts: consumption per fill-up with the average marked, costs by category, and km over the year (this year cumulative from 1 January, last year muted behind it, "+340 km vs last year (on 25 Nov)" at this year's newest reading; the line begins at the purchase date, else the tracking start). After the newest year comes All time: the odometer over the vehicle's life and the total cost of ownership. When entries exist before the tracking start, a note under the consumption chart says where the figures start. Below the year, the total cost of ownership over all years.
5. **Rides**: ride list by month with the distance per month, or the ride map of all recorded tracks; ride detail with track and stats, live recording screen; "add ride" records one or enters one by hand.

**Settings** (reminder notifications on or off and a link to their system settings, whether battery optimization applies to rides, with a way to turn it off, automatic rides, export, import, feedback mode and its reports, About with the version and what's new) is reached from the vehicle switcher and as the last item of every "more" menu outside Settings itself (back returns to where it was opened); the **archived vehicles** are reached from the vehicle switcher.

## Visual style

- "Instrument": a dark gauge-cluster look. Near-black ground, slightly lighter panels with hairline borders, one amber accent.
- Uppercase condensed labels, monospace numerals, the odometer shown as digit cells, a thin progress bar per service interval.
- Status is never colour alone: overdue, due soon and ok always carry a text label.
- Dark only. All colours live in theme tokens so a light palette stays possible later.
- Colour tokens: ground `#0E0F11`, panel `#17191C`, line `#2A2D32`, text `#ECEDEE`, muted `#9BA1A8`, accent `#FFB000`, overdue `#FF6B5A`; markup `#FF2BD6` is the ink of feedback marks and nothing else.
- Type: Barlow Condensed for uppercase labels and buttons, Barlow for content, JetBrains Mono for numbers. The fonts are bundled in the app.
- Shape: panels radius 10, buttons 6 to 8, inset wells 4, 1 px borders, no shadows or gradients.
- Reference designs for the core screens live on the [design canvas](https://claude.ai/code/artifact/12d44dcb-4b81-4979-b031-4b313295d964): overview, garage, add fill-up, timeline, stats, ride recording, ride detail. Screens without a design are derived from those: other forms from add fill-up, other lists from the timeline, other detail screens from ride detail.

### Decisions set by the designs

- **Most urgent task**: overdue before due soon before ok, then the smallest share of its interval left. Compact rows show the remaining distance or time; the exact due date belongs to the task detail.
- **Forms**: large numeric input wells with the unit inside, calculated values appear live once their inputs are filled, optional fields (station, note) start collapsed, the primary action is a full-width button at the bottom. A field error replaces the hint line under the field and never disables saving; tapping save moves focus to the first error.
- **Timeline**: an "add entry" button on the list opens a picker of the four kinds plus an odometer reading, or the matching form directly when a filter is active. Month headings carry a total for the active filter.
- **Ride rows** (Rides tab and timeline): a recorded ride's tile shows its track outline in place of the ride icon.
- **Ride recording**: trip distance is the dominant readout, since the vehicle already shows speed. Stopping needs a 2 second press and hold. Leaving the screen keeps recording; the ongoing notification and a banner on the overview and the Rides tab lead back. States are recording, paused (manual) and auto-paused (standing still), each with a text label.
- **Stats**: one year at a time with a previous and next control, All time after the newest year. Consumption is a line with a dot per fill-up, spaced evenly by fill-up, on a shortened value range, with the average as a labelled reference line and the lowest and highest point labelled directly. Costs by category are rows with the amount as text and a bar showing that category's share of the year's total. One accent colour, no legends.
- **Scrubbing charts**: a horizontal drag or a resting press on a chart shows a guide line at the nearest point, marks it and shows a small tooltip with its values; releasing hides it (no pinning). Vertical drags scroll the page.
- **Entry detail**: facts as label and value rows, notes as a full-width block, an empty optional field reads "Not recorded" and is filled through edit; attachments as thumbnails below. Edit and delete sit behind the "more" button; an expense adds duplicate there.

## Data model

| Entity | Key fields |
| --- | --- |
| `Vehicle` | name, type, make, model, year, plate, vin, purchaseDate, purchasePrice?, startOdometer, archivedAt?, saleDate?, salePrice?, photo?, tyreFront?, tyreRear?, trackingStartDate, trackingStartKm |
| `OdometerReading` | vehicle, date, km, source (manual, fuel, service, ride) |
| `ServiceTask` | vehicle, name, intervalKm?, intervalMonths?, warnKm?, warnDays?, notes |
| `ServiceEntry` | vehicle, reading (its date and km), cost?, diy, workshop?, notes, tasks (n:m to `ServiceTask`) |
| `FuelEntry` | vehicle, reading (its date and km), litres, totalPrice, fullTank, missedPrevious, station?, notes |
| `Expense` | vehicle, date, category, amount, notes? (no reading) |
| `Ride` | vehicle, date, manual, automatic, distance, start?, end?, duration?, movingTime?, avg and max speed?, elevation gain?, title?, notes?, reading? (odometer at the finish, source ride) |
| `TrackPoint` | ride, segment (split at pauses), time, lat, lon, elevation?, speed? (simplified track only) |
| `ParkedSpot` | vehicle (at most one per vehicle), lat, lon, accuracy?, parkedAt (time of the fix), ride? (the ride that saved it), previous spot? (not exported) |
| `RideTrigger` | Bluetooth device address and name, vehicle? (none: last used vehicle) |
| `Attachment` | owner (exactly one service entry, fill-up or expense), file name, mime type, createdAt |

A service or fuel entry points to its `OdometerReading` (source service or fuel), which holds the date and km; editing or deleting the entry does the same to the reading.

Money is stored as integer cents, litres as integer millilitres, distances as metres or whole km, timestamps in UTC, calendar dates as plain dates.

## Tech stack

- Kotlin, Jetpack Compose, Material 3, single activity with Navigation Compose.
- Minimum Android 13 (API 33): system photo picker and the current notification permission model without compatibility code.
- Room (SQLite) for data, DataStore for settings.
- Manual dependency wiring through one small app container, no DI framework.
- WorkManager for the daily reminder check, a foreground service for ride recording.
- kotlinx.serialization for the export format.
- Gradle build, Android SDK and JDK provided by the flake dev shell, `just` recipes for build, test and lint wired into `just check`.
- Distribution by sideloaded APK. The release workflow signs the build in CI (keystore as an encrypted GitHub secret) and attaches it to the release-please GitHub release.

## Future ideas

- **Basemap for rides** (very likely): show tracks on a real map, either online OSM tiles (needs `INTERNET`) or offline map files.
- Automatic export to a user-chosen folder, to pair with Syncthing or similar.
- Home screen widget for quick odometer update or starting a ride.
- Further charts: trends across years, comparing vehicles.
- German translation, configurable units and currency.
- Wear tracking for individual parts (tyre sets, chain kit, brake pads) with their own mileage.
- CSV import from other apps or spreadsheets.
