# Changelog

## 0.1.0 (2026-12-01)


### Features

* **app:** add garage, vehicle form, archive, odometer update and overview odometer ([5326bff](https://github.com/Pyxels/revlog/commit/5326bffbb2f56880c7c180c46116f33330efbb8c))
* **app:** allow android cloud backup and device transfer of app data ([a0053a3](https://github.com/Pyxels/revlog/commit/a0053a392ae1b108048c8862353a474699541738))
* **app:** scaffold app with instrument theme and navigation skeleton ([2258785](https://github.com/Pyxels/revlog/commit/2258785267619b208c5a7921c2b61c9fc0ca1023))
* **costs:** add cost overview aggregation by year and category ([4d5326d](https://github.com/Pyxels/revlog/commit/4d5326d9c991b9e00ea3f501fc028296b8ccb8d5))
* **costs:** log expenses and show all costs and total cost of ownership in timeline, overview and stats ([a567f95](https://github.com/Pyxels/revlog/commit/a567f9524152d2f0d7b2e27a107bf3f45c008a23))
* **costs:** store expenses and the vehicle purchase price and export them in format 3 ([6faf2e4](https://github.com/Pyxels/revlog/commit/6faf2e4e1e430c2412a505de90d65f5630f0a7a6))
* **data:** store vehicles and odometer readings in room, last used vehicle in datastore ([25338de](https://github.com/Pyxels/revlog/commit/25338def1407dc5e6cc388e55348d41a57e8973b))
* **export:** add versioned zip export and validated full-replace import in settings ([acc5bd8](https://github.com/Pyxels/revlog/commit/acc5bd84aa6ce17fd7907b258533158ff122825c))
* **format:** follow the device locale for numbers and dates ([18bb5cb](https://github.com/Pyxels/revlog/commit/18bb5cbad6a3b9daa2dd17af61fda1043414720e))
* **fuel:** add full-to-full consumption, average, cost per km and price per litre ([83c14dc](https://github.com/Pyxels/revlog/commit/83c14dc2a698d467fc7e9b60c3012b30be580446))
* **fuel:** log fill-ups and show consumption and costs in timeline, overview and stats ([708131c](https://github.com/Pyxels/revlog/commit/708131cb555fc06c844e5d80e80e04f1bf878c92))
* **fuel:** store fill-ups with their reading and export them in format 2 ([4eec4a6](https://github.com/Pyxels/revlog/commit/4eec4a668cb8b4539d6d7e11abcd6ec1e332ac97))
* init project ([b68010c](https://github.com/Pyxels/revlog/commit/b68010c087977bcfa7af5d02cb51715b66f14577))
* **odometer:** add current reading, neighbour check and reading age ([038bfc0](https://github.com/Pyxels/revlog/commit/038bfc05bb0ff4e5874b3a4ec01d329bedc3a573))
* **reminder:** add notification transitions for due soon and overdue tasks ([e518a66](https://github.com/Pyxels/revlog/commit/e518a66f11b82285ab32b5a94485914bb9ce0d2f))
* **reminder:** add service task status, due-soon margin and most urgent order ([d8a98e6](https://github.com/Pyxels/revlog/commit/d8a98e6c46902c2b3111c31f881a60f3a6d28b32))
* **reminder:** show task status everywhere, check reminders daily and after saves, and post notifications ([27eb2ca](https://github.com/Pyxels/revlog/commit/27eb2caa2a3e406838ad2ceeacc0d4903881f53c))
* **ride:** add GPX 1.1 export of stored rides ([60b9bab](https://github.com/Pyxels/revlog/commit/60b9bab77a65eee76a0dfc175ab903f302686e30))
* **ride:** add ride stats, track simplification and auto-pause ([420aa57](https://github.com/Pyxels/revlog/commit/420aa57f174bec4c77d1a6b1c32c951e4931f2d3))
* **service:** add service tasks with starter templates, service entries, timeline, entry detail and overview service section ([ee3cdf9](https://github.com/Pyxels/revlog/commit/ee3cdf9048f55a89f221467732c759e60170a077))
* **stats:** show last consumption and average price per litre per year ([fdd6ccc](https://github.com/Pyxels/revlog/commit/fdd6ccc75f1f7f5e2e43dbea524f2fc1455f13de))
* **timeline:** always show the month total ([fb0eb71](https://github.com/Pyxels/revlog/commit/fb0eb71c497fadd68f4cffb397a10e912805404d))


### Bug Fixes

* **app:** guard navigation against double taps, fix insets, header and tab indicator ([70585b8](https://github.com/Pyxels/revlog/commit/70585b8c734ee8f8275d9a569ae8b80da16c9d84))
* **app:** keep sale data on restore, forget archived last vehicle, guard garage select pop ([b140fd7](https://github.com/Pyxels/revlog/commit/b140fd7ec0570f78b257987ae3ff810ae646b7cb))
* **app:** keep shown vehicle current after archive, share vehicle state eagerly, format sale price with root locale ([edc22b2](https://github.com/Pyxels/revlog/commit/edc22b2c3160a37e4ccccd745d2d95f03464484e))
* **costs:** keep year distances unclamped so they sum to the overall and order same-date readings by id ([61c9f63](https://github.com/Pyxels/revlog/commit/61c9f634a9de7ab2f3233f6a3cdd6f7b6606fbf9))
* **export:** refuse imported amounts and litres the forms cannot edit ([28a8f15](https://github.com/Pyxels/revlog/commit/28a8f15bb4bcbf05879111b1a637971a609f8f5b))
* **export:** refuse out-of-range values, cap data.json at 16 MB and delete the file of a failed export ([9c18d60](https://github.com/Pyxels/revlog/commit/9c18d6042fb772f4d4c3ae69fa6f599e02787332))
* **form:** accept only ascii digits in decimal inputs ([7896ddd](https://github.com/Pyxels/revlog/commit/7896ddd4d38047ffc40025a79b9f9292f5c80058))
* **reminder:** cap the default due-soon margin at a quarter of the interval ([5a4fd5a](https://github.com/Pyxels/revlog/commit/5a4fd5af0a4980e049679a5d64e63e583c37148c))
* **reminder:** document dropping of archived tasks and seeding on restore ([897f2b6](https://github.com/Pyxels/revlog/commit/897f2b601611814c8ab350c9b199e8c640b4a1d9))
* **reminder:** ignore a notification tap extra when reopened from recents ([2d837de](https://github.com/Pyxels/revlog/commit/2d837ded2aa2d68f76025f39066db356f24072fc))
* **reminder:** reconcile shown notifications after each check and cancel them before an import ([db6fc49](https://github.com/Pyxels/revlog/commit/db6fc492fe9aad76704f408b1f0715050a631cc5))
* **reminder:** reseed a vehicle's reminders when its purchase date or starting odometer changes ([d8daddc](https://github.com/Pyxels/revlog/commit/d8daddcbf3e172ce3d920bf9891473cd8f875ee5))
* **reminder:** treat negative due-soon overrides as zero ([4e43586](https://github.com/Pyxels/revlog/commit/4e4358691798574fc98af3ce24593625079c89c5))
* **ride:** count the first climb from the lowest point and pin duration to the first raw fix ([1775a71](https://github.com/Pyxels/revlog/commit/1775a71a73548a97c40e9f6a33f1a32a22e012a5))
* **service:** allow a zero due-soon margin and drop the doubled task row padding ([daa08b8](https://github.com/Pyxels/revlog/commit/daa08b8475b3e6172b155cbd1e4945b2a2b4c739))
* **ui:** dim a disabled panel row ([ccb8205](https://github.com/Pyxels/revlog/commit/ccb8205371f490381ae04d19efad25964adfff1b))
