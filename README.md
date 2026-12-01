# revlog

A local-only Android app for a small personal garage: maintenance, fuel, costs and odometer readings for a motorcycle, a car or a few of each. No account, no server, no internet permission. Your data stays on the phone.

## User guide

### Install

revlog is not in an app store. Download `revlog-<version>.apk` from the latest GitHub release and open it on your phone; Android asks once to allow installs from that source. Android 13 or newer is required.

Updates install the same way: open the newer APK and it replaces the old version, keeping your data.

### First start

The app opens on the garage. Add a vehicle with its name, type and starting odometer; make, model, plate, VIN, purchase date and price are optional. Each new vehicle gets a set of starter service tasks for its type (chain lube, oil, brake fluid, HU/TÜV and so on), which you can edit or delete.

Tap the vehicle name in the header to switch vehicles or reach Settings.

### Everyday use

- **Overview**: the current odometer and how old the reading is, the most urgent service tasks, key figures and quick actions. "Update reading" logs a new odometer value in a few taps.
- **Fill-up**: date, odometer, litres, total price and whether the tank is full. Consumption is computed from one full tank to the next, so partial fill-ups are fine. Switch on "missed a fill-up" when you forgot to log one, so that gap is left out.
- **Service**: log what was done (one or more tasks), at which odometer, with cost and workshop or DIY. Logging a task resets its reminder.
- **Expense**: insurance, tax, parts, gear, parking and other costs. "Duplicate" in an expense's menu copies it with today's date, handy for yearly costs.
- **Timeline**: every entry of the vehicle by month, filterable by kind, with a monthly total.
- **Stats**: one year at a time: total cost, cost per km, consumption chart, costs by category, and the total cost of ownership over all years.

**Receipts**: "Add receipt" at the bottom of the fill-up, service and expense forms takes a photo, picks one from your gallery or picks a PDF (a workshop invoice, say); an entry can have several. They show as thumbnails on the entry: a photo opens full screen, a PDF in your PDF app. Photos are stored downscaled (2048 px on the long edge, location data removed), PDFs as they are. Files live in revlog's private storage, and deleting the entry deletes them. A vehicle can also have a photo, set in its form and shown in the garage.

An odometer value that does not fit between the readings before and after it shows a warning. You can still save it (for a replaced instrument cluster, say).

A sold vehicle is archived from the header menu, optionally with sale date and price. It leaves the garage, stops its reminders and keeps its history, which you can view or restore from the garage.

### Reminders

Each service task can have an interval by distance, time or both. A task is "due soon" when about 10% of its interval is left and "overdue" past it; the status always shows as text. revlog checks once a day and after every new reading and posts a notification when a task becomes due soon or overdue. Turn notifications off, or open the system notification settings, in Settings.

### Backup

Settings, Data, Export writes one zip file with all your data to a place you pick (Downloads, a cloud folder, a USB stick). Import replaces all data in the app with the file's content after showing a summary and asking for confirmation. Exports from older revlog versions keep importing.

The export includes receipts and vehicle photos. If Android backup is on in your phone's system settings, revlog's data is included in it as well, but without receipts and photos (Android's cloud backup allows only 25 MB per app); moving to a new phone with the device-to-device transfer keeps them. Keep an export if you want them safe.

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

The git hooks (ktlint with the Compose rules, nix formatters, taplo, yamlfmt, actionlint, commit message check) are defined in `nix/git-hooks.nix`. Run them all with `prek run --all-files`.

### Where things are

- `docs/concept.md`: what revlog does and how it looks, the source of truth for behaviour and the data model. Read it before changing behaviour and update it in the same commit. The screen designs are linked from it.
- `CLAUDE.md`: project conventions.
- `app/src/main/java/de/revlog/app/`: pure domain logic per feature (`odometer`, `reminder`, `fuel`, `costs`, `ride`, `stats`, `export`), Room data layer in `data`, notifications and the daily worker in `notification`, Compose UI in `ui`. Dependencies are wired by hand in `AppContainer`.
- `app/schemas/`: exported Room schemas; every schema change ships a migration.
- `app/src/test/`: fast JVM unit tests for the critical logic only (reminder status, consumption, costs, ride stats and track simplification, GPX, export format with golden files per format version).

Colours, type and shapes come from the theme tokens in `ui/theme`; screens never hardcode them. Dark only.

### Commits and releases

Commits follow Conventional Commits with a scope (`feat(fuel): ...`). release-please reads them on every push to `master` and keeps a release PR open with the next version and the changelog. Merging that PR tags the release, and CI builds the signed release APK and attaches it to the GitHub release.
