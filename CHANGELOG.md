# Changelog

## [0.3.0](https://github.com/Pyxels/revlog/compare/v0.2.0...v0.3.0) (2026-12-02)


### Features

* **navigation:** open settings from every more menu ([292b370](https://github.com/Pyxels/revlog/commit/292b370a25c23a4b1782a710c0999aa8366f9552))
* **rides:** remember where a vehicle is parked ([f18c1a6](https://github.com/Pyxels/revlog/commit/f18c1a61f84afc588d561f3a96e38465758efa57))
* **rides:** show each recorded ride's track outline in the ride list ([1a59b20](https://github.com/Pyxels/revlog/commit/1a59b20de6cb89f11199b1e66718324f6805891e))
* **timeline:** show a recorded ride's track outline on its timeline row ([51bc05a](https://github.com/Pyxels/revlog/commit/51bc05abaed058a3f3446817974e44afdf9a1a4e))
* **vehicles:** add tyre sizes and a tracking start for cost per km and consumption ([62d8704](https://github.com/Pyxels/revlog/commit/62d87047f5c867cd7f79866ebc82f9925daa8a76))


### Bug Fixes

* **navigation:** keep back returning to the opening screen after settings ([13327db](https://github.com/Pyxels/revlog/commit/13327db8b0b1d99e90f3d4a09dd96a7c982d2473))
* **rides:** grey out a running parked fix and stop it when GPS is switched off ([1012822](https://github.com/Pyxels/revlog/commit/101282248cbb1229323c53615fdcf881db693ec2))
* **rides:** keep stale auto-pause lines and repeated fix times from skewing ride stats ([0957dcf](https://github.com/Pyxels/revlog/commit/0957dcfd435bd05731234b6f116d9568df7e1d3b))
* **rides:** reset a ride tile when its row gets another ride, and match the dot to the line ([10e0b93](https://github.com/Pyxels/revlog/commit/10e0b93e4ff94ceb4adeea5be4e5f209fcb149af))
* **rides:** smooth elevation gain and count distance across auto-pauses ([9ed72cd](https://github.com/Pyxels/revlog/commit/9ed72cd42377e239addf868eb02e9011020aba0f))

## [0.2.0](https://github.com/Pyxels/revlog/compare/v0.1.0...v0.2.0) (2026-12-01)


### Features

* **app:** turn off android cloud backup ([631c82d](https://github.com/Pyxels/revlog/commit/631c82d07ed80b65ad30ea224bc001937ab5a2bd))
* **attachments:** add, view and remove receipts on service entries, fill-ups and expenses ([5e444e6](https://github.com/Pyxels/revlog/commit/5e444e606d908ff8cc313e4db853c03879d25823))
* **attachments:** store attachments and vehicle photos with export format 4 ([93d0efb](https://github.com/Pyxels/revlog/commit/93d0efb038c42d77d4d7828d4dd2328d11407903))
* **costs:** show the total cost of ownership on an archived vehicle's history ([502e56b](https://github.com/Pyxels/revlog/commit/502e56bf1ef687991c25c90d505c752a93d5561f))
* **feedback:** add feedback mode with screen pictures, markup and reports saved as one zip ([7d94ead](https://github.com/Pyxels/revlog/commit/7d94eadd0c950ea386ab50826b7a0d1fbbecc72d))
* **ride:** elevation and speed graphs on the ride detail, scrubbed together with the track ([c9ca8e1](https://github.com/Pyxels/revlog/commit/c9ca8e121304b5ecffebd99dc27cdc9181d02ae4))
* **ride:** record gps rides with live screen, ride detail, manual rides and export format 5 ([ec4d3e0](https://github.com/Pyxels/revlog/commit/ec4d3e00f5245dc002e0fe818261f070f9470d24))
* **stats:** scrub the consumption chart for each fill-up's date, consumption and km ([67e5278](https://github.com/Pyxels/revlog/commit/67e527882cebb61e778d2e1d9a1289531bcc765e))
* **vehicle:** add an optional photo on the vehicle form and garage card ([e3e119c](https://github.com/Pyxels/revlog/commit/e3e119cad39566c9f78b783e277ce171ebfb4fa3))
* **vehicle:** ask a new car for a seasonal tyre change and skip its starter task when off ([22658ee](https://github.com/Pyxels/revlog/commit/22658ee4c4867fce11c2ac1c75d72eeff8d033db))
* **whats-new:** show the notes of new versions on the overview and in settings, about ([71940ce](https://github.com/Pyxels/revlog/commit/71940ce677f515d7b75cf4f7c37ceaf5c2ceb9af))


### Bug Fixes

* **attachments:** keep camera captures across process death and freeze picks once saving starts ([e2f9243](https://github.com/Pyxels/revlog/commit/e2f9243e15ae1fa041fe99a1c28cd32699847c43))
* **expense:** open the copy's detail after saving a duplicate ([c75d8ca](https://github.com/Pyxels/revlog/commit/c75d8ca70bb8ce2615c63c1070120f3bc35cce8a))
* **export:** refuse a manual ride with an odometer reading ([091dc66](https://github.com/Pyxels/revlog/commit/091dc6694eed9c7e7599b8f12957ae8f855740fb))
* **feedback:** fit markup strokes to the drawing area's size at each gesture ([e743fcf](https://github.com/Pyxels/revlog/commit/e743fcffcb8234523db264a8ab7f664e7630132c))
* **feedback:** keep marks saved as the report page closes and never pair a marked picture with other marks ([bf6a7c2](https://github.com/Pyxels/revlog/commit/bf6a7c20fbad6d2bd4c1f5ce942126e28335cfde))
* **feedback:** record the current screen when feedback mode switches on ([5ce5862](https://github.com/Pyxels/revlog/commit/5ce586293f178fea38497b5d7bc59c4138b4d1f7))
* **import:** stage only the files data.json names, cap them and always clean the staging up ([93b61a8](https://github.com/Pyxels/revlog/commit/93b61a8a8fed87fb46db6fce643553edd2a5f136))
* **ride:** keep a track scrub on its leg at a turnaround and hit-test without allocating ([b86b49e](https://github.com/Pyxels/revlog/commit/b86b49e88fd4fb68e95c62b4534b4570332d3116))
* **ride:** pause the recording when its service cannot start ([d605f43](https://github.com/Pyxels/revlog/commit/d605f43f32c899c07e7bd27d4cb36716cfb36c53))
* **ride:** save a finished ride once and only for its vehicle, no ride start during an import ([9f2ca52](https://github.com/Pyxels/revlog/commit/9f2ca52c559865a62785cd57aa6ca3dd50e256c2))
* **settings:** say no notes yet on an empty about list and tidy the feedback switch summary ([214a58e](https://github.com/Pyxels/revlog/commit/214a58ece80c4239305075223ab8f7d5a83dd408))
* **timeline:** let filter chips take their own width and scroll so no label clips ([e28e88a](https://github.com/Pyxels/revlog/commit/e28e88af58200681647cb91929d6bf2aeca92f9e))


### Performance Improvements

* **chart:** draw scrub overlays apart from the static charts and clear a scrub only from the gesture that set it ([15a8cc6](https://github.com/Pyxels/revlog/commit/15a8cc691e283c5a6b8168558de2a2d3d6ce1325))
* **ride:** keep the lowest and highest graph value with the ride profile ([efdc957](https://github.com/Pyxels/revlog/commit/efdc957182141db302f8a6d722809359fecbd8f4))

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
