# revlog

A local-only Android app for a small personal garage: maintenance, fuel, costs, odometer readings and GPS rides for a motorcycle, a car or a few of each. No account, no server, no internet permission. Your data stays on the phone.

> [!NOTE]
> revlog is a personal project, made for owning vehicles in Germany. Some things are region specific for now: the HU/TÜV inspection among the starter service tasks, euros as the only currency and metric units (km, litres, l/100 km).

<p align="center">
  <img src="docs/screenshots/overview.png" width="19%" alt="Overview with odometer, quick actions, parked spot and due service tasks">
  <img src="docs/screenshots/timeline.png" width="19%" alt="Timeline of fill-ups, readings and expenses by month">
  <img src="docs/screenshots/stats.png" width="19%" alt="Stats with costs, consumption chart and costs by category">
  <img src="docs/screenshots/rides-map.png" width="19%" alt="All rides on one map with totals">
  <img src="docs/screenshots/ride.png" width="19%" alt="Ride detail with track, elevation and speed">
</p>

## User guide

**Install.** Download `revlog-<version>.apk` from the latest GitHub release and open it on your phone (Android 13 or newer). Updates install the same way and keep your data.

**Vehicles.** Add a vehicle with its name, type and odometer; it gets starter service tasks for its type, which you can edit. Tap the vehicle name in the header to switch vehicles or reach Settings; archive a sold vehicle from the header menu, keeping its history.

**Everyday use.**

- **Overview**: odometer with quick update, quick actions, where you parked, due tasks and key figures.
- **Fuel, service, expense**: log fill-ups (consumption from full tank to full tank), services (resets the task's reminder) and other costs. Attach receipt photos or PDFs.
- **Timeline**: every entry by month, filterable by kind.
- **Stats**: a year's costs, cost per km, consumption and km against last year.
- **Rides**: record rides with GPS (auto-pause, keeps going with the screen off), see the track with elevation and speed, all rides on one map, and export GPX. No map tiles, no internet.

**Reminders.** Service tasks have an interval by distance, time or both. revlog notifies you when one is due soon or overdue.

**Backup.** Settings, Data, Export writes one zip with everything; Import replaces all data with it. revlog stays out of Android's cloud backup, so the export is your backup.

## Developer guide

Everything comes from the Nix flake; with [direnv](https://direnv.net/) the dev shell loads on its own, otherwise prefix commands with `nix develop -c`.

```sh
just          # lists the recipes
just build    # debug APK
just test     # JVM unit tests
just check    # the commit gate: flake checks (incl. git hooks), build, tests, lint
just install  # release APK onto the phone connected through adb
```

- `docs/concept.md` is the source of truth for behaviour, data model and design; `CLAUDE.md` holds the conventions.
- Code lives in `app/src/main/java/de/revlog/app/`: domain logic per feature, Room in `data`, Compose UI in `ui`, wired by hand in `AppContainer`.
- Commits are Conventional Commits; release-please turns them into releases, and CI attaches the signed APK. A user-facing change adds a line to `WHATS-NEW.md`.

## License

revlog is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE).
