# Family Travel Planner (`家族お出かけ・旅行プランナー`)

[![Keep Android Open](https://img.shields.io/badge/Keep_Android_Open-keepandroidopen.org-10B981?style=for-the-badge&logo=android&logoColor=white)](https://keepandroidopen.org)
[![Latest Release](https://img.shields.io/github/v/release/chi20253032/travel-planner?style=for-the-badge&label=GitHub%20Releases&color=4F46E5)](https://github.com/chi20253032/travel-planner/releases/latest)
[![Android CI](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/android-ci.yml)
[![Windows CI](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml/badge.svg)](https://github.com/chi20253032/travel-planner/actions/workflows/windows-ci.yml)

A family-first **Android & Windows Desktop** travel planning suite—bringing itinerary design, live trip readiness analytics, split-expense settlement, printable travel booklets ("Shiori"), multi-turn Gemini AI assistance, bidirectional Wi-Fi LAN sync, and Shizuku power tools together in one cohesive ecosystem.

- **Latest Signed Android APK**: [`travel-planner.apk` on GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest)
- **Latest Windows Installer**: [`FamilyTravelPlanner-Setup.exe` & Portable ZIP on GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest)
- **Platforms**: Android 13–17 (`minSdk 33`, `targetSdk 37`) & Windows 10/11 64-bit (standalone installer with bundled runtime)
- **Open Distribution**: Proud supporter of [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org)

---

## Keep Android Open

> **Android must remain an open platform where device owners are free to install software of their choice.**
>
> Supporting independent APK sideloading, GitHub Releases, Obtainium, and Shizuku workflows via [**Keep Android Open (`https://keepandroidopen.org`)**](https://keepandroidopen.org). `#KeepAndroidOpen`

---

## What's New in v28.2.0

**The app updates itself.** Finding a new version was easy, getting it was not: without Shizuku the button in the settings led nowhere, and the one on the home screen left you with a file somewhere in the browser.

- **On the phone** one button fetches the new version, checks that it is complete and signed by the same hand, and hands it to Android, which asks once. After the first time it does not even ask. Shizuku and Obtainium work as before.
- **On Windows** the app looks for a new version when it starts, fetches the installer, checks it, closes, is replaced and opens again.
- What is new can be read before updating, and when something goes wrong the card says what, with a button to try again and one for the browser.
- **Installing the Windows version over the old one** put the look, the language and dark mode back to the beginning, and broke the app when it was still open. Now it asks nothing it knows already, waits until the app is closed, and leaves no parts of the old version behind.
- **On a computer** the window has the paper plane of the phone instead of the cup of Java, opens in the middle and never larger than the screen; the menu beside the clock speaks the language of the app; and a button under the mouse can still be read, where a grey block used to hide its words.
- **Signing in on a computer** could not work: Google refuses to send a browser back to a computer for a client made for the web (`redirect_uri_mismatch`), and that is the only client the app has. Now the phone, which is signed in already, brings the computer along: the computer shows a code with its place in the Wi-Fi and a key made for that moment, the phone reads it, lets you choose the account, and hands Google's proof over, encrypted with that key. No password is typed, and nothing leaves the home network but the sign-in at Google itself.
- **The places of the plan on the map**: for the eighteen best known towns the app took a short cut and put every stop on the middle of the town. Now each stop is looked for by its own name and town, the hotel by the name of the hotel, nothing further than 120 km from the trip is believed, and the app says how many it found. Stops that an earlier version left in the middle of the town are looked for again.
- **No weather without a place**: "未定" was looked up as if it were a town, and its weather was shown as that of the trip.
- **Dyed glass** (Liquid Glass alone): a colored button used to be a veil over what is behind it, so red over green turned brown. Dyed glass swallows every color but its own: it is multiplied with what is behind it and glows in its own color, lit from above. How dark the dye has to be for white words is worked out with the same formula. At night the pale colors of a dark theme are turned into deep ones of the same hue.
- **Clear glass everywhere**: messages come out of the bar above as clear glass instead of a gray slab, and the light that falls through the cards onto what is behind them no longer repeats like a pattern.
- **Small things that were wrong**: in dark mode the headings of the days were black on dark; the part "Other" of the budget could not be changed; every new trip set out from Tokyo Station, now from where the last one did; looking back during a trip counted places that were still ahead as visited.
- **Lighter on a computer**: one beating dot in the header kept the whole window being painted sixty times a second. Dot, rain and the waves of the progress bars now rest after half a minute without a touch and while the window is in the task bar, and ask for no frame while they do.
- **Trips sent as a link are locked**: they were left in plain on a public server whose addresses are a few letters long. Now they are encrypted (AES-GCM) on the device, and the key is only in the part of the link behind the `#`, which is never sent to any server. Links from earlier versions still open; earlier versions cannot open the new ones.
- **The AI on a computer** only worked for those who knew how to set an environment variable, and answered everybody else with that word. Now the AI tab says in two steps where to get a key, tries it, and keeps it on this computer only: never in a backup, a shared trip or an exported file.
- **The first trip on a computer** was made up: "booked", with 18,500 yen spent and two more people to share the costs. Now it is an example that says so in its title, with a real place and nothing booked or paid, and it leaves when you make or receive a trip of your own. A place without a title is enough for that, as on a phone. Deleting a trip also removes its notes, rooms, messages, photos and stamps from the file on the computer.
- **Typing**: amounts, days and times open the keyboard with the digits, a key or a code is not "corrected", and Enter does what the button beside the field does (send, add, search). A name of a trip no longer takes a line break.
- **Words**: some two hundred messages in Japanese spoke of "real-time sync", "promoted notifications", "dry runs" and "standby buckets". They now say what happens, in words a grandparent knows. The weather card no longer says "Updated sunny".

### v28.1.0

**The window behind the glass has weather of its own** (with the style set to Liquid Glass only):

- **Snow and ice**: when it snows where you are going, flakes drift behind the cards and settle on their upper edges, and below freezing ice grows in from the frame.
- **A fogged window** when there is fog where you are going. Wipe it with a finger; it clears along your stroke and slowly mists over again.
- **Stars** on a clear night, instead of the clouds of the day.
- Or choose the weather yourself, under the style in the settings. What lies still is drawn once and rests when nobody looks.
- Rain asks less of the graphics chip than in 28.0.0 and looks the same, dot for dot.

**Easier to read on a phone.** Every tab was looked at as Android draws it, in Japanese and English, by day and by night:

- The phone's own clock and battery stay visible when the app is dark and the phone is light, and the other way round.
- Headings break between words, never within one, and keep room beside a button.
- Days are called by name in every language ("2日目", not "Day2") on the cards, in the booklet, on the web page, in the car and in the search.
- The strip on the home screen shows how ready you are, with the number no longer cut off.
- **Large letters fit too**: with the phone's letters set to 1.3 times on a narrow phone, buttons go to the next row and names take a second line instead of ending in dots. All seven tabs and 22 windows were read word by word, in English as well.
- The driving display says "about 5 h 10 min" instead of a number of minutes, and reckons with town, country road or motorway by the distance.

**The Yokohama trip again, by the clock.** The home screen was opened at ten moments, from the evening before until the day after, and left open until the night bus arrived: what is now, what comes next and how long is left were right each time.

**Put right what was entered.** Expenses, meals, places to go, things to pack and members can be changed afterwards; a member's new name is taken over wherever the old one stood.

- Tick off a payment of the settlement once it was made: everyone is even, and the trip did not get dearer.
- **Choose the days of a trip on a calendar**: tap the day you leave and the day you are back; the days between fill like water. A date may also be typed as you like ("2027/5/2", "5月2日"); one the app cannot read is said at once, instead of quietly switching off the countdown, the day guide and the reminders.
- **Costs are shared by those who really travel**: whoever sets the app up is one of the family, and a real name takes the place of the nameless "Family" and "Child" the Windows version begins with, who used to get a share of every bill.
- **The search forgives how a word is written**: "とまと" finds "トマト", "bbq" finds "ＢＢＱ", several words may come in any order ("昼食 2日目"), and booking numbers are found too.
- **An expense put right on two phones at once stays one expense**: the two corrections are put together, and only the same field changed twice is asked about.
- **A new stop goes to the day you are looking at**, stays in view, and the next one starts an hour later instead of at the same minute. The day chips show exactly the days of the trip.
- **Photos open large**: swipe from one to the next, pinch or tap twice to come nearer, with the day, the hour and the place above. From the album and from the look back at the trip.
- **A time capsule is really sealed**: its words stay hidden until the year comes. It can be opened early or thrown away.
- **Seats on the Shinkansen in all sixteen cars and every row** (it used to be eight cars and the first five rows), two and two in first class; who sits where is listed below and shows in the guide of the day when the train is next. Car 3 is a reserved car on the Nozomi now.
- **A map that follows the finger**: drag it, throw it, pinch it, turn the wheel or tap twice; before, it jumped by whole squares and showed four of them. The stops of a day carry their numbers, a press on one says its time and name and finds the way there, and one button shows them all. "Search around here" looks where the map looks, not at the place where the app was made.
- **The weather on the days of the trip**: the app knew only today's. Now the home screen and the schedule show every day of the trip as soon as it can be forecast (16 days ahead), and during the trip it says from when until when rain is likely. It is kept on the phone for when there is no network, one press puts what that weather asks for on the packing list, and the notices in the morning and the evening before name it too. The schedule has a heading for each day with its date, and distances nobody walks no longer say how long the walk is.
- **Pictures that show what they mean**: the calendar, home, chat, notes, lock, settings, search and five more were all drawn as the same dot, a pin was a globe and a trophy a sparkle. 30 of them have a drawing of their own now, and on a coloured button they are cut out instead of being a white blot.
- **Tools you do not use can be put away**: the seven "extension" switches changed nothing at all. Six real tools have a switch now, and one that is off leaves the home, plan and family screens; the search still opens it.
- **Plain words**: about 450 headings, buttons and notes said things like "GPS map & OpenStreetMap discovery", "system health log" or "sharing hub". They now say what the thing is for, in Japanese and for the tools in English too.
- **What comes next follows the clock**: the driver's screen, the taxi window and the notice that stays on screen kept naming the last stop of the evening before until something about the trip was changed. They now move on by themselves.
- **Where you are is where you are**: the speed in the car, the arrow to the meeting place and the dot on the map stood still from the moment the app was opened. They now follow every second while they are on screen, and rest when the app is not. A position from yesterday no longer passes for here, no distance is made up while nothing is known, and the weather of Tokyo is no longer shown under the name of a town that could not be found.
- **In the car**: the next stop moves on by itself, and navigation goes to the place of a stop or meeting point instead of searching for its words.
- **The moon** is worked out to within the hour (it was up to 14 hours off, and a day behind in the morning). The clouds are those of this evening and no longer those of the afternoon, over the place of the trip.
- **Every tool is found by its name**: the search knew 13 of the tools; now it also finds the games, the taxi, the driving display, the audio guide, the sky, sharing, looking back and the device check.
- **Taxi**: the app never noticed that a taxi app was installed and always opened a website. Now it opens the app, S.RIDE takes the place of Waymo (not yet open in Japan), Uber gets the place itself, and no fare is shown for a distance nobody gave.
- **Places nearby** are the nearest ones now (the map gave whichever it liked within 2.5 km), under the name on their sign instead of its English version, with how far they are, the kitchen and the opening days in words. Parks, playgrounds, zoos and aquariums are found too, and large buildings that the search used to miss.
- **The page you show your family over the Wi-Fi has a lock now**: anyone in the same network, a hotel for instance, could open it and change the trip. It opens only with the key in its address, shown as a QR code for the family to scan, and other websites can no longer reach it.
- **The browser inside the app** opens the shared page again, shows pages that stayed blank before, and Back goes to the page before instead of closing the window. The phone's reading voice is found on every phone.
- **The shared page itself**: copying a code really copies it now, the weather, the sky and the shops are those of the trip and never those of Tokyo by mistake, and what a browser cannot do on such a page (tell where the phone is) is no longer offered there.
- **When a computer serves the shared page, its buttons work**: until now nothing that the family pressed or typed there was saved. Everything they change now shows in the app at once, and the other way round.
- **"Send by Bluetooth" is called what it does**: the button in the sharing window has always synced the trips with the family group.
- **The shared page on a phone**: the title of the trip was hidden under buttons, fields showed only "1" or "0" without saying what they are for, and names of pictures stood among the words. All of that is readable now, and an iPhone no longer zooms in when a field is touched.
- **The notice of the trip that stays on the phone** did not come at all on the first release of Android 16. It does now.
- **Photos straight from the camera** can be read: for receipts, tickets and the AI every picture over 6 MB was turned away, which most cameras exceed. Pictures of iPhones (HEIC) are read too.
- **The whistle for when someone is lost** goes on until it is stopped. On a phone it fell silent after four and a half seconds while the button still said it was sounding. It is a real whistle now, three blasts at a time, and is heard with the phone on silent too.
- **The bath timer** goes on when you change the tab, lock the phone or close the app, and a notice tells when the quarter of an hour is over. It was lost before. Notices carry the sign of the app now instead of a grey "i".
- **The audio guide** offers the places of your trip to tap, reads the whole introduction instead of its first lines, leaves out the readings in brackets, and speaks on a Mac too.
- **Sending a trip by Bluetooth** works between phones that were never paired: the one that waits can be found, asks for what it needs, and waits two minutes instead of half a minute. "Sent" is said only once the other phone has all of it. Earphones and watches are no longer offered.
- **Without a signal** the app says so, in plain words, instead of `Unable to resolve host "api…"`. The same goes for answers that take too long and limits that are reached.
- **Printing the booklet and saving it as a PDF** from a phone opens the print screen again: Android refused every try, because the app asked for it without a screen. On a computer the print window opens by itself too, instead of only the page.
- **Looking around in 360°** shows real places now instead of coloured shapes: Mt. Fuji mirrored in the lake at sunrise, the Milky Way over a tent, the beach of Atami with its town and Hatsushima, the bamboo path of Arashiyama with the river and the Togetsukyo bridge behind one. The world sticks to the finger, and with a phone held up it follows where the phone points; the arrow to the meeting place no longer loses its direction in an upright phone.
- **On Android 17** the page of the trip can be opened by the family again: the phone asks for the permission that Android 17 wants for it, and only when you switch the page on.
- **Bedwars** is a real game now: gather iron, buy wool, build a bridge over the deep, break the red bed and push the other one off. Tap where to go, or use the arrow keys and the space bar on a computer; three levels, a shop with swords, armor and a wall around the bed, and nothing needs a connection.
- **On a computer** the battery is no longer said to be full and 36 degrees warm: what is not known is not shown.
- **The AI knows your trip**: it was told how many stops there are and not one of them, so it could not say what is planned tomorrow. Now it knows the itinerary, the meals, what is still to pack, the budget, the weather of each day and what time it is, but no booking numbers, tickets or health notes. An answer may also take as long as it keeps coming: long booklets used to be cut off after 25 seconds. It can suggest to move a stop or take one out as well, always for you to press, with the day and the time shown, and to undo.
- **The look is chosen at the start**: the first setup shows all looks, Liquid Glass among them, drawn live side by side; before, one had to find them in the settings. Each step of the setup now starts at its top.
- **Games that are games**: the hub listed dozens of titles with the same five questions behind them, and the board game told you to go two squares on and left you standing. Now there are 40 questions on five subjects with the reason for each answer, a quiz made of your own schedule, a slide puzzle of your own photos in two sizes, and a board game for the whole family with your stops on it.
- **Where we meet again**: the arrow of the crowd mode pointed to Tokyo station for "the information desk" and other ideas, and from Osaka while the phone did not know where it is. Now it points only to places somebody has stood at and to the stops of the day, says so when it cannot know, and one press keeps the place where you stand. The car and the web page follow the same rule.
- **Deleted by a slip?** The message about it brings it back.
- A new meal goes to the day you choose, at the usual hour of that meal, instead of always at noon today.
- Times are understood however they are typed ("9時半", "930", "3 pm"), and adding the same thing twice says so.
- A child's health card (age, weight, medicine, allergies) can be written in the app itself.

**Calendars that agree.** A trip that starts near the end of a month was exported with wrong dates; that is fixed. The whole trip now goes into the calendar with all its days, and files from Google, Apple or Outlook come in on the right day and at the right hour.

### v28.0.0

**A whole trip, played through.** Two adults and a child, a night bus out, a flower expo, a bullet train back: the trip was planned, travelled and looked back on in tests from the first screen to the last, and what got in the way was fixed.

- **A night bus stays the current stop until it arrives**, the morning's notice waits until just before getting off, and the evening's one says when the bus leaves.
- **Honest ways**: no walking time is made up after a ride or between places more than 200 km apart; the plan's own times count there.
- **A trip lasts as long as its stops do**, even past the number of days in its label.
- **Liquid Glass** (with the style set to Liquid Glass only): rain runs down the window when it rains where you are going, water leans when the phone is tilted, and the map wears clear glass. No heavier than 24.0.0.
- **Phone check**, one card after the other: how smoothly a list runs (with the dropped frames counted), the widget, reading aloud and listening, and a QR code. The result can be copied.
- **Maps without a connection**: what was looked at once on the map is there again without a network.
- **A word before the budget is gone**: when spending heads over the budget, the day's card and the next expense say by how much, and what each day from tomorrow may cost.

### Since 14.0.0

| Version | What came |
|---|---|
| 27 | Glass that follows the hour and the weather; a family sync that keeps deletions |
| 26 | Bookings, plans for rain, roles, trips made from earlier trips, two small widgets |
| 25 | "Go back to yesterday" without a network; a sync that loses nothing on a bad connection |
| 24 | Water wherever the app is touched, written in or finished |
| 23 | Today at a glance, what follows a delay, photos by place, looking back, receipts that are split |
| 22 | Material and the app's own style as a real mix, all texts in the other languages too |
| 18-21 | Liquid Glass: clear, refracting, merging; a lighter start and lighter frames |

---

## Installation

### Windows Desktop (`.exe` Installer or Portable)
1. Download **`FamilyTravelPlanner-Setup.exe`** from [GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest) (no external Java installation required—runtime bundled inside).
2. Run our custom **Liquid Glass × M3 Expressive** Setup wizard (supports 9 languages, 7 color themes, Light/Dark preview, live progress ring, per-user install without UAC, and matching Liquid Glass uninstaller in Windows Installed Apps).
3. Or extract **`FamilyTravelPlanner-Windows-Portable.zip`** anywhere and launch `FamilyTravelPlanner.exe`.

### Android (`.apk`, Obtainium, or Shizuku)
1. Download **`travel-planner.apk`** from [GitHub Releases](https://github.com/chi20253032/travel-planner/releases/latest).
2. Optionally verify integrity against `travel-planner.apk.sha256` (`sha256sum -c travel-planner.apk.sha256`).
3. Or add `https://github.com/chi20253032/travel-planner` to **Obtainium**, or update directly inside **Tools / Settings -> Shizuku Power Suite**.

---

## Development & Local Build

### Checks
```bash
scripts/check.sh            # all tests of Android and the desktop, and the release build
scripts/check.sh tests      # only the tests
scripts/check-updates.py    # libraries, plugins and Gradle versions that have a newer stable release
```

### Android (Kotlin + Jetpack Compose)
- **Requirements**: JDK 25, Android SDK (`platforms;android-37.2`, `build-tools;37.0.0`), Gradle 9.9.4, Firebase `app/google-services.json`.
- **Commands** *(use `gradle`, not `./gradlew`)*:
  ```bash
  gradle :app:assembleDebug
  gradle :app:testDebugUnitTest --tests "com.example.CoreFoundationUnitTest" --tests "com.example.ShioriPureUnitTest"
  ```

### Windows Desktop (`/desktopApp`, Kotlin / Compose Multiplatform + JDK 25)
- **Linux / CI test & CMP UberJar build**:
  ```bash
  gradle --no-daemon :shared:desktopTest :desktopApp:test :desktopApp:packageUberJarForCurrentOS
  bash desktop/scripts/build-jar.sh
  ```
- **Windows standalone `.exe` Installer build** *(requires JDK 25 + Gradle 9.9.4 + built-in Windows .NET 4 `csc.exe`, zero Inno Setup required)*:
  ```powershell
  .\desktop\scripts\build-windows-installer.ps1 -Version "28.1.0"
  ```
  Outputs `dist\FamilyTravelPlanner-Setup.exe`, `dist\FamilyTravelPlanner-Windows-Portable.zip`, and `.sha256` checksums.

### GitHub Actions Workflows
- **`android-ci.yml`**: Builds Android debug APK and runs JVM unit tests on every push/PR to `main`.
- **`windows-ci.yml`**: Generates the desktop icon, runs `:shared:desktopTest`, `:desktopApp:test`, `--smoke-test`, and packages `FamilyTravelPlanner-Setup.exe` & Portable ZIP on `windows-latest`.
- **`android-release.yml`**: Multi-platform release pipeline building and attaching both **Android (`travel-planner.apk`)** and **Windows (`FamilyTravelPlanner-Setup.exe` & Portable ZIP)** artifacts + SHA-256 checksums to GitHub Releases.

---

## License

No explicit open-source license is currently specified for this repository. Until a license file is added, please do not redistribute, modify, or use the source code commercially without explicit permission from the repository owner.

## Open-source notices

- The Liquid Glass style uses [AndroidLiquidGlass (backdrop)](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant, licensed under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).
