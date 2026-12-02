# revlog

A local-only Android app for a small personal garage: maintenance, fuel, costs, odometer readings and GPS rides for a motorcycle, a car or a few of each. No account, no server, no internet permission. Your data stays on the phone.

## User guide

### Install

revlog is not in an app store. Download `revlog-<version>.apk` from the latest GitHub release and open it on your phone; Android asks once to allow installs from that source. Android 13 or newer is required.

Updates install the same way: open the newer APK and it replaces the old version, keeping your data. After an update the overview shows what changed until you tap OK; Settings, About lists the notes of every version.

### First start

The app opens on the garage. Add a vehicle with its name, type and starting odometer; make, model, plate, VIN, purchase date and price are optional. Each new vehicle gets a set of starter service tasks for its type (chain lube, oil, brake fluid, HU/TÜV and so on), which you can edit or delete. A new car asks "Seasonal tyre change?": switch it off for all-season tyres and the car gets no tyre change reminder.

Tap the vehicle name in the header to switch vehicles or reach Settings.

### Everyday use

- **Overview**: the current odometer and how old the reading is, the most urgent service tasks, key figures and quick actions. "Update reading" logs a new odometer value in a few taps.
- **Fill-up**: date, odometer, litres, total price and whether the tank is full. Consumption is computed from one full tank to the next, so partial fill-ups are fine. Switch on "missed a fill-up" when you forgot to log one, so that gap is left out.
- **Service**: log what was done (one or more tasks), at which odometer, with cost and workshop or DIY. Logging a task resets its reminder.
- **Expense**: insurance, tax, parts, gear, parking and other costs. "Duplicate" in an expense's menu copies it with today's date, handy for yearly costs.
- **Timeline**: every entry of the vehicle (rides included) by month, filterable by kind, with a monthly total.
- **Stats**: one year at a time: total cost, cost per km, consumption chart, costs by category, and the total cost of ownership over all years. Drag sideways across the consumption chart (or press and hold) to read each fill-up's date, consumption and km.

**Receipts**: "Add receipt" at the bottom of the fill-up, service and expense forms takes a photo, picks one from your gallery or picks a PDF (a workshop invoice, say); an entry can have several. They show as thumbnails on the entry: a photo opens full screen, a PDF in your PDF app. Photos are stored downscaled (2048 px on the long edge, location data removed), PDFs as they are. Files live in revlog's private storage, and deleting the entry deletes them. A vehicle can also have a photo, set in its form and shown in the garage.

An odometer value that does not fit between the readings before and after it shows a warning. You can still save it (for a replaced instrument cluster, say).

A sold vehicle is archived from the header menu, optionally with sale date and price. It leaves the garage, stops its reminders and keeps its history, which you can view or restore from the garage.

### Rides

"Ride" on the overview (or "Add ride" on the Rides tab) records a ride with the phone's GPS; revlog asks for precise location once, used only while it records. The live screen shows the trip distance large, plus speed, time, average and max speed and the track so far. Pause and resume as you like; standing still pauses by itself. Stopping needs a 2 second hold. You can leave the screen or lock the phone: the notification and a banner on the overview lead back. If the app gets closed mid-ride, the ride comes back paused.

After stopping, give the ride a title and a note and, if you like, the odometer reading, then save. Only the stats and a simplified track are kept; the ride detail draws the track on a plain grid (no map, no internet) with elevation and speed graphs below it, and exports it as GPX for other apps. Drag across a graph or along the track to see the same spot on all three. Rides you did not record can be entered by hand with date, distance and note.

Some phones stop apps in the background to save battery, which ends a recording. While that applies to revlog, the Rides tab, the live screen and Settings show a notice; its button opens Android's dialog to exempt revlog.

### Reminders

Each service task can have an interval by distance, time or both. A task is "due soon" when about 10% of its interval is left and "overdue" past it; the status always shows as text. revlog checks once a day and after every new reading and posts a notification when a task becomes due soon or overdue. Turn notifications off, or open the system notification settings, in Settings.

### Feedback

Settings, Feedback mode puts a Feedback button at the top right of every screen. Tapping it takes a picture of revlog's own screen and lets you say what happened (bug, idea or other); you can draw on the picture to point at something. A report also keeps the screen, the last screens and actions (never anything you typed), app and Android version, device and screen size, but none of your data. Reports stay on the phone, outside the export; Settings, Feedback, Reports lists them, saves them all as one zip file to share, and deletes them.

### Backup

Settings, Data, Export writes one zip file with all your data to a place you pick (Downloads, a cloud folder, a USB stick). Import replaces all data in the app with the file's content after showing a summary and asking for confirmation. Exports from older revlog versions keep importing.

The export includes receipts, vehicle photos and ride tracks, and it is your backup: revlog stays out of Android's cloud backup. Moving to a new phone with Android's device-to-device transfer copies all data, files included.

## Developer guide

### Setup

Everything comes from the Nix flake: JDK, Android SDK, `just` and the git hooks (Gradle runs through the committed wrapper). With [direnv](https://direnv.net/) the dev shell loads when you enter the directory; otherwise prefix commands with `nix develop -c`. Missing tools go into `nix/devshell.nix`, never installed globally.

```sh
just          # lists the recipes
just build    # debug APK
just test     # JVM unit tests
just lint     # Android lint, warnings fail
just check    # the commit gate: flake checks (incl. hooks), build, tests, lint
just apk      # release APK
just install  # release APK onto the phone connected through adb
```

The git hooks (ktlint with the Compose rules, nix formatters, taplo, yamlfmt, actionlint, commit message checks: Conventional Commits and the what's new line) are defined in `nix/git-hooks.nix`. Run them all with `prek run --all-files`.

### Where things are

- `docs/concept.md`: what revlog does and how it looks, the source of truth for behaviour and the data model. Read it before changing behaviour and update it in the same commit. The screen designs are linked from it.
- `CLAUDE.md`: project conventions.
- `app/src/main/java/de/revlog/app/`: pure domain logic per feature (`odometer`, `reminder`, `fuel`, `costs`, `ride`, `stats`, `export`), Room data layer in `data`, notifications and the daily worker in `notification`, the ride recording service in `recording`, Compose UI in `ui`. Dependencies are wired by hand in `AppContainer`.
- `app/schemas/`: exported Room schemas; every schema change ships a migration.
- `app/src/test/`: fast JVM unit tests for the critical logic only (reminder status, consumption, costs, ride stats, track simplification and storage, recording log, track projection, GPX, export format with golden files per format version).

Colours, type and shapes come from the theme tokens in `ui/theme`; screens never hardcode them. Dark only.

### Commits and releases

Commits follow Conventional Commits with a scope (`feat(fuel): ...`). release-please reads them on every push to `master` and keeps a release PR open with the next version and the changelog. Merging that PR tags the release, and CI builds the signed release APK and attaches it to the GitHub release.

`WHATS-NEW.md` holds the notes the app shows after an update, in the user's words: every change a user sees or does adds one line (`- ` and one sentence) under `## Unreleased`. The release PR gets the version's section from those lines by itself (`.github/whats-new-release.sh`, also `just whats-new-release <version>`), and the GitHub release's text is that section. `just test` checks the file's format and that `version.txt` has a section. The commit-msg hook refuses a `feat` or `fix` commit that changes `app/src/main` without touching `WHATS-NEW.md`; put `[no-whats-new]` in the message when nothing changes for a user.

## License

revlog is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).
