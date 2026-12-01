# Changelog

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
