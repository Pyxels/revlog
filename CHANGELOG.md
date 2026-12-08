# Changelog

## [0.6.1](https://github.com/Pyxels/revlog/compare/v0.6.0...v0.6.1) (2026-12-08)


### Bug Fixes

* **rides:** show the name a Bluetooth device was given in the system settings ([0566603](https://github.com/Pyxels/revlog/commit/0566603414acdcf580ed9b630d2748315e008941))
* **rides:** wait five minutes for the device before saving an automatic ride ([2ef2fee](https://github.com/Pyxels/revlog/commit/2ef2feea9f501aed54197456166acc3b6e4d6454))

## [0.6.0](https://github.com/Pyxels/revlog/compare/v0.5.0...v0.6.0) (2026-12-03)


### Features

* **rides:** combine a recorded ride with the next one ([93b5750](https://github.com/Pyxels/revlog/commit/93b5750c01d8e956e8ba6b01ab0ecc9d0959238c))
* **rides:** move a saved ride to another vehicle from its edit ([471038b](https://github.com/Pyxels/revlog/commit/471038b09ceef31f924dcd1fc70f86f90bc278fe))
* **rides:** start and save rides automatically from a paired Bluetooth device ([fabb707](https://github.com/Pyxels/revlog/commit/fabb7075d168bb74a9bbcaf71b52e31a19c400b7))


### Bug Fixes

* **rides:** forget unseen device links and recheck a moved ride's odometer ([5eef8d2](https://github.com/Pyxels/revlog/commit/5eef8d29f6f96c7630fa7ad970483333ea9c9562))
* **rides:** harden automatic rides against races, lost links and killed waits ([8523ce9](https://github.com/Pyxels/revlog/commit/8523ce9df05b00d5148c4eed6adb0f2b0d65fe17))
* **rides:** tell a too long combine apart and close the sheet when the next ride changes ([9a3cb5d](https://github.com/Pyxels/revlog/commit/9a3cb5dcf19888d662a32acb86ec535288773698))

## [0.5.0](https://github.com/Pyxels/revlog/compare/v0.4.2...v0.5.0) (2026-12-02)


### Features

* **parking:** wait for a better GPS fix and save it by hand ([b55c0b0](https://github.com/Pyxels/revlog/commit/b55c0b059b1ea7e000ab4ddac4adb10ec3eff867))


### Bug Fixes

* **odometer:** count a tracking start with its own odometer as a reading ([6ec3403](https://github.com/Pyxels/revlog/commit/6ec340381ad8909c9469bed72df5c9382eefc3e1))
* **parking:** ask before "I parked here" replaces the saved spot ([31bbaf6](https://github.com/Pyxels/revlog/commit/31bbaf6926fb407dc6c378ec6461ae8967694d6f))

## [0.4.2](https://github.com/Pyxels/revlog/compare/v0.4.1...v0.4.2) (2026-12-02)


### Bug Fixes

* **stats:** keep the km chart start label clear of the end labels ([b774215](https://github.com/Pyxels/revlog/commit/b77421547fb07f42e2ac8f4d62882160f761f28d))

## [0.4.1](https://github.com/Pyxels/revlog/compare/v0.4.0...v0.4.1) (2026-12-02)


### Bug Fixes

* **stats:** start the km charts at the purchase or tracking start and mark it ([8b2e556](https://github.com/Pyxels/revlog/commit/8b2e55640f8688d6abbef78b56e9e94170aafeb6))
* **stats:** start the km year line at 0 when the first reading is below the starting odometer ([61287b4](https://github.com/Pyxels/revlog/commit/61287b4796784c1e53f1281288bbc43de24b662c))

## [0.4.0](https://github.com/Pyxels/revlog/compare/v0.3.0...v0.4.0) (2026-12-02)


### Features

* **parking:** share the parked spot ([0b64656](https://github.com/Pyxels/revlog/commit/0b64656ddac5e3bf8c92310fe442785a052c42d8))
* **rides:** count the kilometres of each ride on roads never ridden before ([318a4dc](https://github.com/Pyxels/revlog/commit/318a4dc3d3c96a2da1ca4aab6cf844a4f91c04d3))
* **rides:** show all ride tracks on a map in the Rides tab ([3f20a65](https://github.com/Pyxels/revlog/commit/3f20a6576e13a9746b89df2cd5a5593337c8c23d))
* **stats:** chart the kilometres over the year against last year, and the odometer over all time ([629fde4](https://github.com/Pyxels/revlog/commit/629fde4b9c87d98727004a1154b2f56edd88b906))


### Bug Fixes

* **overview:** show the due service tasks and key figures ([6c2c82d](https://github.com/Pyxels/revlog/commit/6c2c82d41e83a1fd5f73b1fdf8982e93ee42572d))
* **rides:** dim the other tracks while a ride is selected on the map ([5392ab6](https://github.com/Pyxels/revlog/commit/5392ab6e7f46bb3705f100a916fdcdecb056442d))
* **rides:** step through every ride on a shared road by tapping it again on the map ([c0eb417](https://github.com/Pyxels/revlog/commit/c0eb417e27e0a74c09f85bf8e09627f86bf8669a))

## [0.3.0](https://github.com/Pyxels/revlog/compare/v0.2.0...v0.3.0) (2026-12-02)


### Features

* **navigation:** open settings from every more menu ([b157e77](https://github.com/Pyxels/revlog/commit/b157e772a42a05548f55c1ed5bf39b69219a604e))
* **rides:** remember where a vehicle is parked ([ce631e9](https://github.com/Pyxels/revlog/commit/ce631e9f5ac8f70154db88be67edf463dd7e844c))
* **rides:** show each recorded ride's track outline in the ride list ([4767124](https://github.com/Pyxels/revlog/commit/476712448533190389247429cb63b9e292d038e8))
* **timeline:** show a recorded ride's track outline on its timeline row ([2eb7ece](https://github.com/Pyxels/revlog/commit/2eb7ece1abaf3d998ad4bf269af386acfb9c22a3))
* **vehicles:** add tyre sizes and a tracking start for cost per km and consumption ([758208a](https://github.com/Pyxels/revlog/commit/758208a903f714529348759124c84ff485108ff2))


### Bug Fixes

* **navigation:** keep back returning to the opening screen after settings ([edb8063](https://github.com/Pyxels/revlog/commit/edb8063d8e00826c954de51cd44f714e6358f3f6))
* **rides:** grey out a running parked fix and stop it when GPS is switched off ([14a0f28](https://github.com/Pyxels/revlog/commit/14a0f2852b1c021de730f023378869e9449b92a4))
* **rides:** keep stale auto-pause lines and repeated fix times from skewing ride stats ([80201fb](https://github.com/Pyxels/revlog/commit/80201fbb4df509a58646b3e5ae891968bbdee8ef))
* **rides:** reset a ride tile when its row gets another ride, and match the dot to the line ([684ef7b](https://github.com/Pyxels/revlog/commit/684ef7b3be72407a704eb9b89194c75343f35529))
* **rides:** smooth elevation gain and count distance across auto-pauses ([72b44c6](https://github.com/Pyxels/revlog/commit/72b44c6d0ebdb1d90bbb643ef0e1a74f0a60f291))

## [0.2.0](https://github.com/Pyxels/revlog/compare/v0.1.0...v0.2.0) (2026-12-01)


### Features

* **app:** turn off android cloud backup ([3dcc1a2](https://github.com/Pyxels/revlog/commit/3dcc1a20a6680401473acc4f4558a39f6de2d397))
* **attachments:** add, view and remove receipts on service entries, fill-ups and expenses ([6edcfc1](https://github.com/Pyxels/revlog/commit/6edcfc1617c5a1f634e3be69fa0f7620453dda50))
* **attachments:** store attachments and vehicle photos with export format 4 ([10e4298](https://github.com/Pyxels/revlog/commit/10e429844f5eebfe074b840ce8745e02ab58a87a))
* **costs:** show the total cost of ownership on an archived vehicle's history ([525ce98](https://github.com/Pyxels/revlog/commit/525ce98480af14e401f6a0a08cfa6ffffd4adffb))
* **feedback:** add feedback mode with screen pictures, markup and reports saved as one zip ([7b0ed5d](https://github.com/Pyxels/revlog/commit/7b0ed5d4a2a8da77bd01909e2624c17a3ea1874f))
* **ride:** elevation and speed graphs on the ride detail, scrubbed together with the track ([2ff3626](https://github.com/Pyxels/revlog/commit/2ff362623d7ac61bd40082d49991a89d5d42a82c))
* **ride:** record gps rides with live screen, ride detail, manual rides and export format 5 ([ca04305](https://github.com/Pyxels/revlog/commit/ca043059b4379730a9ca6fef3458841b585e0567))
* **stats:** scrub the consumption chart for each fill-up's date, consumption and km ([bee92d0](https://github.com/Pyxels/revlog/commit/bee92d0ad0ae3d0ec6487b9d3512dcaf90be5e13))
* **vehicle:** add an optional photo on the vehicle form and garage card ([88d6894](https://github.com/Pyxels/revlog/commit/88d68947f4aa13a1fb37ebe456d984adc23e4836))
* **vehicle:** ask a new car for a seasonal tyre change and skip its starter task when off ([72a28e2](https://github.com/Pyxels/revlog/commit/72a28e25968354d38f8062f3c68b8b1f3f63f87d))
* **whats-new:** show the notes of new versions on the overview and in settings, about ([2330d46](https://github.com/Pyxels/revlog/commit/2330d467bbab5a8a1388d80a22a01f53da485692))


### Bug Fixes

* **attachments:** keep camera captures across process death and freeze picks once saving starts ([1ca93fd](https://github.com/Pyxels/revlog/commit/1ca93fd04296cc318ac596489c49680b777cd2de))
* **expense:** open the copy's detail after saving a duplicate ([8915eff](https://github.com/Pyxels/revlog/commit/8915eff68acc69971a68fb8e616a6d97673905bf))
* **export:** refuse a manual ride with an odometer reading ([07e4c75](https://github.com/Pyxels/revlog/commit/07e4c757d55c4206fe63ae532da9c868bd3fdd26))
* **feedback:** fit markup strokes to the drawing area's size at each gesture ([08713d3](https://github.com/Pyxels/revlog/commit/08713d3a7ca547e16c4ec40fff1a33def78354da))
* **feedback:** keep marks saved as the report page closes and never pair a marked picture with other marks ([1c3fc10](https://github.com/Pyxels/revlog/commit/1c3fc10c707341301e8817aec935f914457cde10))
* **feedback:** record the current screen when feedback mode switches on ([bfd7760](https://github.com/Pyxels/revlog/commit/bfd7760772a1b17fd27f037421efb683cabf9303))
* **import:** stage only the files data.json names, cap them and always clean the staging up ([1ae06e7](https://github.com/Pyxels/revlog/commit/1ae06e7661ed5a517e2291ae5ac3bfc0161cf6f6))
* **ride:** keep a track scrub on its leg at a turnaround and hit-test without allocating ([3c5eb33](https://github.com/Pyxels/revlog/commit/3c5eb330f668e6228ec115f0974d2b32331ae719))
* **ride:** pause the recording when its service cannot start ([1efaf97](https://github.com/Pyxels/revlog/commit/1efaf974c71a5be6aa27c99d926c95f4eecabee1))
* **ride:** save a finished ride once and only for its vehicle, no ride start during an import ([68d149c](https://github.com/Pyxels/revlog/commit/68d149c95b855f85a9266316d6b6fdebb7dc760b))
* **settings:** say no notes yet on an empty about list and tidy the feedback switch summary ([bb791ea](https://github.com/Pyxels/revlog/commit/bb791eab5c69eb82296e293faad9f8c9e119811b))
* **timeline:** let filter chips take their own width and scroll so no label clips ([61d86e7](https://github.com/Pyxels/revlog/commit/61d86e7b155772b91feb1ac3b5e448057eb2cdc7))


### Performance Improvements

* **chart:** draw scrub overlays apart from the static charts and clear a scrub only from the gesture that set it ([72ffbc8](https://github.com/Pyxels/revlog/commit/72ffbc86588ce8d02a1b5b6016fe6129b50daa5c))
* **ride:** keep the lowest and highest graph value with the ride profile ([daf573f](https://github.com/Pyxels/revlog/commit/daf573f753b3f8a29242444e06ea50d9c711bdec))

## 0.1.0 (2026-12-01)


### Features

* **app:** add garage, vehicle form, archive, odometer update and overview odometer ([268ea10](https://github.com/Pyxels/revlog/commit/268ea10412bd6e0b0583d01ed80bd8912728e487))
* **app:** allow android cloud backup and device transfer of app data ([b5c50b0](https://github.com/Pyxels/revlog/commit/b5c50b03d8ad380355cf161a4472eb9e9673edb1))
* **app:** scaffold app with instrument theme and navigation skeleton ([a6d22c8](https://github.com/Pyxels/revlog/commit/a6d22c837b9a308c48607d66e5611d5ed2a55bda))
* **costs:** add cost overview aggregation by year and category ([97c9f80](https://github.com/Pyxels/revlog/commit/97c9f8041f0875081bd81447731d9f102349f228))
* **costs:** log expenses and show all costs and total cost of ownership in timeline, overview and stats ([c85d51a](https://github.com/Pyxels/revlog/commit/c85d51a53bc2bad1e767bf2ee061109dc712b614))
* **costs:** store expenses and the vehicle purchase price and export them in format 3 ([f506401](https://github.com/Pyxels/revlog/commit/f506401b26dcf6f389a057d03e2e036f5b79ff10))
* **data:** store vehicles and odometer readings in room, last used vehicle in datastore ([44aeef8](https://github.com/Pyxels/revlog/commit/44aeef808ad95222c25c2d1c2bec191004a939af))
* **export:** add versioned zip export and validated full-replace import in settings ([3842992](https://github.com/Pyxels/revlog/commit/38429929de24118cee294e23bb56d12fd37d4754))
* **format:** follow the device locale for numbers and dates ([3163de9](https://github.com/Pyxels/revlog/commit/3163de9dea12bd229298694ccbab389e7eef4f83))
* **fuel:** add full-to-full consumption, average, cost per km and price per litre ([f0bc7b4](https://github.com/Pyxels/revlog/commit/f0bc7b4b9a0f630bcb07e3035f39348b6b157f69))
* **fuel:** log fill-ups and show consumption and costs in timeline, overview and stats ([8b0507d](https://github.com/Pyxels/revlog/commit/8b0507d76311df90cc105a044354dfeb11c357bc))
* **fuel:** store fill-ups with their reading and export them in format 2 ([8eb0886](https://github.com/Pyxels/revlog/commit/8eb0886e3c3be267b6012ce42c0ab0cb62a79005))
* init project ([6d6dcbc](https://github.com/Pyxels/revlog/commit/6d6dcbc1e5f3b20183f619ff34fabf98cedc2cbe))
* **odometer:** add current reading, neighbour check and reading age ([4559a8f](https://github.com/Pyxels/revlog/commit/4559a8fb8b0fea403fcfa7e474004fe3d74ca124))
* **reminder:** add notification transitions for due soon and overdue tasks ([cbc34a8](https://github.com/Pyxels/revlog/commit/cbc34a8335fc16995e98ddf6966722357e643570))
* **reminder:** add service task status, due-soon margin and most urgent order ([f88e23c](https://github.com/Pyxels/revlog/commit/f88e23cf11c65ca306fefbc6f4f9aba0b0604e0e))
* **reminder:** show task status everywhere, check reminders daily and after saves, and post notifications ([c4f69a6](https://github.com/Pyxels/revlog/commit/c4f69a64da0e7996335ea090d0ad7a4d7c73a46c))
* **ride:** add GPX 1.1 export of stored rides ([804c165](https://github.com/Pyxels/revlog/commit/804c1653e262713d106c923784172627b5e091a5))
* **ride:** add ride stats, track simplification and auto-pause ([ad881b2](https://github.com/Pyxels/revlog/commit/ad881b26094375dec5a2ec3ae217ccc8d76889b4))
* **service:** add service tasks with starter templates, service entries, timeline, entry detail and overview service section ([f399db1](https://github.com/Pyxels/revlog/commit/f399db1f54af3044f0186cb804494ccd037c2715))
* **stats:** show last consumption and average price per litre per year ([effd307](https://github.com/Pyxels/revlog/commit/effd307afb391225b44c13c4da378104e0ae2557))
* **timeline:** always show the month total ([3db59bb](https://github.com/Pyxels/revlog/commit/3db59bb6d9991bac6a8e5466edd61422c5653766))


### Bug Fixes

* **app:** guard navigation against double taps, fix insets, header and tab indicator ([85ab510](https://github.com/Pyxels/revlog/commit/85ab51013d54645e1c93f92017d34852bd282d2c))
* **app:** keep sale data on restore, forget archived last vehicle, guard garage select pop ([b9f933c](https://github.com/Pyxels/revlog/commit/b9f933cc1d5c39a695c5fdf32d3edf7e7068f720))
* **app:** keep shown vehicle current after archive, share vehicle state eagerly, format sale price with root locale ([7c26245](https://github.com/Pyxels/revlog/commit/7c26245e038f4bd6a8d8fc5246b727a069e3ce5e))
* **costs:** keep year distances unclamped so they sum to the overall and order same-date readings by id ([67d9c77](https://github.com/Pyxels/revlog/commit/67d9c770cfa98e2d1fb7db0924d9fff717a4cd1b))
* **export:** refuse imported amounts and litres the forms cannot edit ([6a70629](https://github.com/Pyxels/revlog/commit/6a7062960def8a5990bb196b7448876caf4060df))
* **export:** refuse out-of-range values, cap data.json at 16 MB and delete the file of a failed export ([9587667](https://github.com/Pyxels/revlog/commit/9587667a382565de0d5ecc30ad8eb38b14ddc86c))
* **form:** accept only ascii digits in decimal inputs ([2f020ea](https://github.com/Pyxels/revlog/commit/2f020ea83ce4d32bc8147b9266f4600b29ef61e3))
* **reminder:** cap the default due-soon margin at a quarter of the interval ([28cd2ec](https://github.com/Pyxels/revlog/commit/28cd2ec7801fff8f2293ec978054f2cf8cb1aaaa))
* **reminder:** document dropping of archived tasks and seeding on restore ([7d4876c](https://github.com/Pyxels/revlog/commit/7d4876ce8b8e59c9881e0240e3efd944f8daec60))
* **reminder:** ignore a notification tap extra when reopened from recents ([f5e9231](https://github.com/Pyxels/revlog/commit/f5e92319c107db4b4a2023e3d75e7842ca9d15a1))
* **reminder:** reconcile shown notifications after each check and cancel them before an import ([d529af3](https://github.com/Pyxels/revlog/commit/d529af3d9e50a529e88f09707ffed637ec097f9e))
* **reminder:** reseed a vehicle's reminders when its purchase date or starting odometer changes ([035eaed](https://github.com/Pyxels/revlog/commit/035eaed4b3f5b23934b9a63fff23b75b210dc5f8))
* **reminder:** treat negative due-soon overrides as zero ([86ff1d8](https://github.com/Pyxels/revlog/commit/86ff1d80af373f03a96961154db4336a7a8ba835))
* **ride:** count the first climb from the lowest point and pin duration to the first raw fix ([44f1b92](https://github.com/Pyxels/revlog/commit/44f1b92d76534015adeb8005b13b63036b959094))
* **service:** allow a zero due-soon margin and drop the doubled task row padding ([5b15517](https://github.com/Pyxels/revlog/commit/5b155178575fad1ae728923074e7df445ccace54))
* **ui:** dim a disabled panel row ([8e3fc00](https://github.com/Pyxels/revlog/commit/8e3fc00f08e41932d80362a89d3c81379cc4771d))
