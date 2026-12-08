# What's new

revlog shows these notes after an update: on the overview until OK, and all of them in Settings, About. Plain and short, in the user's words.

- Every change a user sees or does gets one line under Unreleased: a dash, a space and one sentence ending in a full stop.
- A release turns Unreleased into its version section by itself (`.github/whats-new-release.sh`); a version with nothing to show reads `Nothing user-facing.`
- Newest first. `just check` fails when a line breaks a rule or the app's version has no section; a `feat` or `fix` commit to the app without a line here is refused unless its message says `[no-whats-new]`.

## Unreleased

## 0.6.1

- An automatic ride now waits five minutes for its device to reconnect before it saves.

## 0.6.0

- A ride split in two, say by a fuel stop, can be combined with the next ride from its detail's menu.
- A ride saved for the wrong vehicle can be moved to the right one in its edit, odometer and parked spot included.
- Your car or helmet intercom can start a ride when it connects and save it when it disconnects; set it up in Settings, Automatic rides.

## 0.5.0

- "I parked here" now waits for a better GPS fix while you watch the accuracy improve, and saves when you tap Save spot.
- "I parked here" now asks before replacing the spot you saved, so a stray tap cannot lose it.
- A tracking start you set with its own odometer now updates the odometer and your service tasks.

## 0.4.2

- The labels on the km over the year chart no longer overlap when you bought or started tracking the vehicle this year.

## 0.4.1

- The km charts begin when you bought the vehicle or started tracking it, and mark that day when they reach further back.
- The km over the year chart no longer dips below zero when your first reading is below the starting odometer.

## 0.4.0

- Share where your vehicle is parked with friends or family, as a maps link they can tap.
- The overview now shows the due service tasks and key figures.
- Stats show your kilometres over the year next to last year's, and the odometer over all time.
- Rides show how many kilometres were on roads you had never ridden before.
- The Rides tab has a map of all your rides, where the roads you ride most glow brightest.

## 0.3.0

- Recorded rides show their track outline in the ride list and the timeline instead of the ride icon.
- revlog remembers where each vehicle is parked, from the end of a ride or "I parked here" on the overview, and opens it in your maps app.
- Vehicles can now store their front and rear tyre sizes, shown on the garage card.
- A new tracking start date and odometer per vehicle lets you add older entries without skewing cost per km and consumption.
- Settings can now be opened from the ⋮ menu on any page that has one.
- Elevation gain and the elevation profile of newly recorded rides are much more realistic.
- Distance covered while crawling in stop-and-go traffic now counts toward a recorded ride.

## 0.2.0

- An archived vehicle's history starts with its total cost of ownership, sale price included.
- Fill-ups, services and expenses can carry receipts: photos from the camera or gallery, or PDFs.
- A vehicle can have a photo, shown on its card in the garage.
- Record rides with GPS, with a live screen, a track drawing, ride stats and GPX export.
- Rides you did not record can be entered by hand with date, distance and note.
- Drag across the consumption chart to read each fill-up's date, consumption and distance.
- A ride's detail shows elevation and speed graphs; dragging on a graph or the track marks the same spot on all three.
- revlog stays out of Android's cloud backup: the export is your backup.
- After an update, the overview shows what changed, and Settings, About lists every version's notes.
- Feedback mode in Settings adds a Feedback button to every screen, to note a bug or an idea with a marked-up picture of the screen.
- Adding a car asks whether it gets a seasonal tyre change, so a car on all-season tyres skips that reminder.

## 0.1.0

- First release: a garage of vehicles with odometer readings, service tasks with reminders, fuel log, expenses and costs.
- Export all data to one file and import it again.
