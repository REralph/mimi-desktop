# Mimi desktop: user guide

The detailed guide to every page. For an overview, see the [README](../README.md).

Mimi desktop is a Windows companion to the Mimi phone app (Kotlin + Compose Desktop, same dark glass
look and Material 3 as the phone). It shows a **copy of the phone's data** — the phone is the source of
truth. Everything is read-only here except what you do on purpose, and that is always sent to the
phone, which checks it and does the saving itself: a dream you press **Save dream** on, a habit you
tap on a day, an event or a task you add. Until a phone is paired it shows no data,
only the Phone page to connect one.

## Pages
- **Skin care** — your products, the evening plan (UV forecast for your town optional), see below
- **Calendar** — month grid with your work times, each evening's skin-care product and the zinc days (faded for days still to come), today's cell in a glowing red neon frame, at 45% of its first brightness — half, then 10% lower (`ui/NeonFrame.kt`, one number `NEON_BRIGHTNESS` sets it; it replaces the lilac border the selected day has, so today shows as selected by its tint), in three columns: on the **left** the **Supplements** card (where you tick off what you've taken — by name and time of day, never how many) and, under it, the **Skin care** schedule (where you tick tonight off) — swapped round on 2026-11-21 —, in the middle the month grid — **a smooth scroll since 2026-11-21**, see "The scrolling month grid" below —, and on the **right**, from the top, the **Habits** information (the phone's exact numbers) and the **Tasks** card (the selected day — a table of what is on it, then its habits as emojis — and under it the Upcoming list, where events and tasks are listed, each with its emoji and a tick for done). Pick a day, tap a habit's emoji to record it on that day (tap again to clear), or press **Add task** for it. Click the month's name (or **Year**) for the **Month Overview** — the whole year as one table, see below
- **Gym** — workout history with sets
- **Dreams** — list + editor (drafts / saved) with Copy, Paste and Save dream (see below)
- **Jobs** — the jobs you are applying for, in a table with where each one stands (applied, interview, offer, accepted, unsuccessful), worked out from your job folders and from the emails in your Gmail; a **Connect Gmail** button in its header (PC7.1) that says whether the mail is connected and to which address, and opens where you connect (robinson8@gmail.com). Lives on this PC only and needs no phone — see "Jobs" below
- **Life** — 80 years as 960 monthly neon squares (date of birth comes from the phone). A month that is **done is a red neon frame with a red glow round a see-through blackish window with a small four-armed spiral in it, like a starry black hole** — and **no season colour behind it**, so the red stands alone on the black and the page's stars; one **still ahead is a white outline with a white glow round a blackish middle** (almost none of the season's colour shows inside it); the month you are in now is a red outline with a faint red fill over the same blackish middle. Behind and between the months not yet done runs a **background colour per season** — winter blue, spring green, summer gold, autumn rust, each 20% darker than it first was (UK meteorological seasons; a month takes the season of its middle day) — with a small key top-right, and the season is also named on the line that appears when you click a square. The grid zooms with the window — squares, rows and age labels grow when you make the window bigger and shrink when you make it smaller — and lays the 80 years out as four blocks of 20 (ages 0–19 | 20–39 | 40–59 | 60–79) in a wide window or two blocks of 40 in a tall narrow one, whichever makes the squares bigger
- **Phone** — pairing, connection status, what has been shared
- **👾 countdown** (a button in the top bar — just the emoji, like the phone's — that shows and hides a card at the top of the Calendar's right-hand column, above Habits) — counts down to your next days off (Automatic), or to a date you press **on the main calendar** (Pick your own date arms it; only the time drops down in the card), at a time you type in a floating box or press on a round-key number pad; see "Day off countdown" below

## Connect to your phone (once)
1. Phone and PC on the same Wi-Fi, with the updated Mimi app on the phone.
2. On the PC: the **Phone** page shows a **QR code**.
3. On the phone: ☰ menu → **Desktop link** → **Scan PC code**, and point it at the code.

That's all. The phone takes the code's key as its own, and the PC finds the phone by itself and saves the pairing. (No typing; if
you ever want to, **Enter address and key instead** on the Phone page — and **Pair by hand** on the phone's page — still do it the old way.
From a terminal the same thing is `gradlew pair -Pa2.address="…" -Pa2.key="…"`.)

After that the app remembers the phone and shows its last data on start, then syncs with it by itself: once as the app opens, every 15
seconds while the phone answers, and — while it doesn't — quickly at first (after 2, 3 and 5 seconds, then every 8) and then less and less
often the longer the phone stays away (every 15 s after the first minute, every 30 s after a few minutes, every minute after a quarter of an
hour, never slower than every two minutes), so the connection returns on its own as soon as the phone can be reached without the PC knocking
all night on a phone that isn't there. **Sync now** is only there if you're impatient.

### Finding each other fast (2026-11-27)
A phone with its screen off can be asleep to the network: Android pauses its apps, and a knock on the door gets no answer. So the phone does
not wait to be asked — **it tells the PC "I'm here"**:
- **a short signed message** (`LinkHello`, a UDP datagram to port 47320 on this PC, which listens for it — `link/HelloListener.kt`) sent whenever the phone
  **joins the Wi-Fi**, **wakes up** (screen on, unlocked), **opens Mimi**, brings its link up, and **every ~15 minutes** while it is on Wi-Fi (the phone's
  *Check in by itself* switch, which needs no notification). It goes to the PC the phone last synced with and to the whole of that network, and only when the
  phone is on the network that PC lives on — never on the office's or a café's Wi-Fi. It is signed with the pairing key, so nobody else can make one, and it
  holds nothing that identifies the phone from one message to the next.
- **The PC then asks the phone for its data at once**, at the address the message came from — which is also how it learns the phone's new address when the router
  has given it another. A message that leads nowhere (the phone has gone again, or it was not the phone's) changes nothing on screen.
- The PC also looks **at once**, whatever the schedule says, when **its window comes to the front**, when **its own network changes** (the cable or Wi-Fi came
  back, or it got a new address) and when it **wakes up from sleep** — and the quick looks then start again.
- **Searching the whole network** for a phone that has moved (about 250 connections) is no longer done every few seconds: once as the app opens, when you press
  **Sync now** or one of the reasons above happens, and otherwise after 20 seconds, 1 minute, 5 minutes, 15 minutes and then every half hour.
- **When it can't be reached, the Phone page says why**, from how the attempt failed: *refused* (the phone is on the network but Mimi's link isn't running on it —
  open Mimi, or switch **Keep it on** on), *timed out* (asleep, or off this Wi-Fi), *no route* (no network) or *blocked on this PC* (Windows said "access
  denied" at once, before anything was sent: a VPN's kill switch or a firewall — this is what Proton VPN does to the home network, and while it does the PC does not
  even search the network for the phone). The activity log (`%APPDATA%\a2-desktop\activity.log`) names the same kind in its `sync phone unreachable` lines
  (`[timed out]`, `[refused]`, `[no route]`, `[blocked on this PC]`), and notes `link look now` (and why) and `link hello from the phone`.
- If port 47320 is taken (a second copy of Mimi) there is simply no listening in that copy; the first one hears the phone.

**If the phone's address changes** (a router can give it a new one), the phone's hello tells the PC at once; otherwise the app notices the phone has gone from
where it was, asks the other devices on this PC's own network whether a Mimi phone is there (see above for how rarely), and carries on with the new address. The
phone shows a short fingerprint of its key (never the key), so the app only ever sends its key to its own phone.

**If the phone can't be reached** the Phone page says so, and says when **a VPN is running on this PC** — a VPN can stop the PC reaching
anything on the home network, and then nothing on the network (not even the router) answers (checked on this PC on 2026-11-27 with Proton VPN
connected: ping and TCP to the router both failed). Pause the VPN, or let it reach local devices — in Proton VPN that is **Settings → Connection →
Advanced settings → Allow LAN connections** (a paid-plan setting, on by default; Proton's page: protonvpn.com/support/lan-connections) — and the
connection comes back by itself: the PC **looks again the moment the VPN is switched off** (it checks the network adapters every 5 seconds). The
phone's "I'm here" cannot get through a blocked home network either, so while the VPN blocks it nothing in either direction helps.

On the phone, Desktop link stays on in the background without any notification (Android requires a background service to post one; Mimi's
is on a channel that is switched off, so nothing shows in the notification shade, the status bar or the lock screen). The Desktop link
page has the switch **Keep it on**, on by default, and an **Allow in background** button so Android doesn't pause it while the screen
is off. It starts when the Mimi app opens and again after the phone restarts. With the switch off **the link is up whenever Mimi is on
the phone's screen (any page, since 2026-11-27) and for a few seconds at each check-in**; the PC only reaches the phone at other times through the
phone's own "I'm here" (above). Two things on the phone's Desktop link page decide how reachable it is: **Keep it on** (the background service) and
**Check in by itself** (the ~15-minute check-in, on by default); **Allow in background** (Android's battery allowance) makes both run on time with the screen off.

How it is protected: the connection is plain HTTP on your Wi-Fi, so nothing relies on the network being private. Every request is signed
with the pairing key (100 random bits), every reply is encrypted with it, requests can't be replayed, and the phone ignores anything from
outside your local network. "Create new key" on the phone (or "Forget" here) cuts the link. The code on the Phone page holds a key made
for that pairing; it is only on screen while you are pairing.

Stored on this PC in `%APPDATA%\a2-desktop`: the pairing, the last copy of the phone's data, and `outbox.json` (changes waiting for the
phone, see below) — plain JSON, readable by your Windows user. "Forget" deletes them.

**The Phone button** (top bar, every page; redesigned 2026-11-27 — see "The jelly phone" below): just the jelly phone, big, with **no word under it**, and its **own neon**: **green** while the phone answers; **yellow round its screen, with its aerial beating very slowly**, while the phone is paired but not answering (so a link that has gone quiet shows
wherever you are, not only on the Phone page); the dull phone with no neon before any phone is paired. The Phone page says how many changes are waiting and, if the phone has been quiet a while, to open Mimi on it
(same Wi-Fi as this PC).

### Changes made while the phone can't be reached
You can still add, change and delete **events and tasks**, record **habits**, and tick **skin care and supplements**, when the phone isn't reachable (it is off the Wi-Fi,
asleep, or a VPN is in the way). The change shows on screen at once — a deleted event stays gone, a new one appears — and is kept on this PC
(`outbox.json`, so closing the app loses nothing). **The next time the phone answers**, the waiting changes are sent to it in the order they
were made, each dated with the moment it was made; then the screen shows what the phone now holds.

If something was changed on **both** sides meanwhile, **the later change wins**: the phone remembers when it last changed each event and
task, and keeps its own if that is later than the PC's change. The PC then drops its change and says so on the Phone page ("Delete event
“Haircut”: the event was changed on the phone after that change was made, so the phone's version was kept"). Deleting something the phone
has already deleted is simply done; changing something the phone has since deleted is dropped with a note. Something added and then
deleted (or changed) while offline is added once as changed, or never sent. A change whose answer is lost on the way is sent again with
the same request number, so the phone never adds it twice. The Phone page lists what is waiting. (Not queued: dreams saved with **Save
dream**, which still needs the phone to answer and says so if it doesn't.)

**Skin-care and supplement ticks are queued the same way** (they used to be refused). A tick, an un-tick, a chosen product or a changed
setting made while the phone is out of reach is shown on the cards at once — the tick is drawn, and can be tapped off again — and waits in
the same list (the Phone page says "Skin care change" or "Supplements change"). When the phone answers it is sent, in order, dated with the
moment it was made, and the cards then show what the phone holds. A tick and its un-tick on the same evening collapse into the later one.

**For each thing in the record the later change wins, whichever side made it.** The phone remembers when each *thing* last changed — one
evening (its tick, its product, a no), one supplement on one day, one setting, one extra product — whether the change was made on the
phone or came from the PC. A waiting PC change is applied only to the things the phone has **not** changed since the PC made it: tick an
evening on the PC while offline, and if the phone un-ticks that same evening later, the phone's stays; if the PC's was later, the PC's is
kept. Things the phone didn't touch are taken from the PC as made. (The two clocks are the devices' own, so they should be right to within
a few seconds — both set themselves from the internet.) The moment is only sent to a phone app that announces it understands it
(`features` in its snapshot, `care.stamps`); an older phone app is sent the plain request, which it applies as before (so it can't
tell which change is later — update the phone app for that).

## Install and run
**Normal use:** open **Mimi** from the shortcut on your Desktop (or the Start menu). It is a
standalone program — no console, no Gradle — installed in `%LOCALAPPDATA%\Programs\Mimi`.

**Install or update:** double-click `install.bat` in this folder. It builds the app, replaces the
installed copy (closing it first if it's running) and refreshes the shortcuts. Your pairing and phone
data are never touched. (`install.bat -NoBuild` reinstalls the last build without rebuilding.)

**If something goes wrong:** every problem is written to `%APPDATA%\a2-desktop\crash.log`. If the
app ever has to close it says so and shows that path. Send me that file.

**For development**
- `run.bat` / `gradlew.bat run` — run straight from the source
- `gradlew.bat test` — unit tests; interop tests that run this app against the phone project's real
  link server (when `..\..\AndroidStudioProjects\a2` is present); and a smoke test that clicks
  around every page hundreds of times, with sample data, phone data, an unreachable phone and an
  empty phone, failing on any exception
- `gradlew.bat renderPreviews` — one PNG per page in `build/previews` (no window needed)
- `gradlew.bat renderIcon` — redraws the app icon

## Layout
- `model/` — data classes for what the desktop shows
- `data/DesktopStore.kt` — all app state; fed by `applySnapshot` (sample data or the phone's)
- `link/` — the phone link: `LinkProtocol.kt` and `LinkCrypto.kt` are **copies** of the phone
  project's `link/` files (the interop test fails if they drift apart), plus client, storage and
  controller
- `logic/` — the phone's streak rule, streaks, Information lines and Life-in-Months counting, copied
  so both apps show the same numbers
- `ui/` — one file per page, plus the navigation bar along the top (slimmed from 64 dp to 46 dp on 2026-11-26: smaller emoji and labels, a 26 dp jelly phone)
- `ui/TitleBar.kt`, `ui/WindowResize.kt`, `Main.kt` — the window's own frame (see below)

## Habits, events and tasks from the desktop
**Since 2026-11-26 the old Journal card is two cards.** The **Journal** (PC1.4; until 2026-11-21 it was called Tasks, which no longer fitted: it holds things tied to different dates) is now at the **top of the Calendar's LEFT column, above Supplements**, and holds
the selected day only (the "Journal" header opens and closes it). The **Upcoming list** is its own card, **PC1.16, at the very top of the RIGHT column** — under the 👾 countdown card (PC1.14) when that is showing, above the Vitality card (PC1.15), with the **⏳ button** (PC1.4.13)
in its top-right corner; the numbers inside it (1.4.7 the list, 1.4.7.n its rows, 1.4.14 the ⏳ window, 1.4.15 Undo) did not change. The **Habits** information card (PC1.6, the phone's exact numbers) is the last card in the right column, under Vitality. The Journal's part is the selected day — select a day in the Calendar and it shows, top to bottom:
**Add task** at the left and the day's **date** at the right (PC1.4.2; "TODAY" under it when it is today); the **Habits** that can be recorded by hand, as just their emoji (the name appears when
the pointer rests on one); and, just below them, the **Recurring** row — see "The Recurring row and the Upcoming list" below. The table of everything on the day (PC1.4.6) that used to be here was removed on 2026-11-21 (see "What the Selected day card lists" below for what it was). Tap a habit to record it on that day on your phone, tap it again to clear it. Pick another day and the
whole card changes with it, past or future. There is no streak line and no work-times line in it. **Add task** is the one button for
adding (there used to be two, Add event and Add task): an emoji, a name, and how it repeats — *Doesn't repeat* (something to do once), or
every N **days / weeks / months / years**, so "water change every 2 weeks" is one task — add it to that day and it joins the Upcoming list.
(Events can no longer be *added* from the PC; the ones already on the phone still show, and can still be edited, deleted and marked done.)
It goes to the phone, which checks it and writes it with the same code its own
screens use (so a habit you've linked to another behaves exactly as if you'd tapped it on the phone);
the desktop then shows what the phone says it now holds and re-syncs. The streak habit can't be recorded by
hand — it is worked out from your other habits, as on the phone. If the phone can't be reached
nothing changes anywhere and you get a message. The phone lists "Last change from the desktop" on its
Desktop link page. Same security as dreams (signed, encrypted, replay-proof, local network only).

### The Recurring row and the Upcoming list (Journal card, 2026-11-21)
- **Recurring (PC1.4.9)** — just below the Habits, a row of emoji that goes sideways (a thin bar appears under it when there are more than fit), one button for each task or event the phone has that **comes round again**
  (each title once, the soonest due first; a thing the phone lists as *One-time* is not in it). **Press one to say you have done it**, on the day selected on the Calendar (today when that day is still to come) — the very same
  tick as the Upcoming list's; press again to take it back. An emoji is **lit** (full colour on a lilac square) only **on the day it was done on** — a tick made on the 18th is not shown as pressed on the 19th, the 20th or any later day (the Upcoming list's tick still says it is done) — and the rest are a little shaded; pressing one that is not lit records it as done on the day you are looking at (moving the day if another had been ticked); the hover tip says its name and when it was last done. It is PC1.4.9.n for the n-th button. Nothing is
  drawn when nothing recurs.
- **Upcoming (PC1.4.7)**, as of the day selected on the Calendar (rewritten 2026-11-25):
  - **Anything that does not recur is always listed, at full brightness**, until you tick it (then it leaves).
  - **Anything that recurs stays OUT of the list until it is a few days from being due** (its *lead*), then **appears dimly, gets brighter every day, and is at full brightness on the day it is due**.
    Leads: **bed sheets / bed cover 2 days, 10% water change 3 days, haircut 4 days, anything else 3** (found by words in the title). After the day it stays at full brightness and says **"3 days overdue"**.
    A line under the list says how many recurring things are "resting" (out of the list for now).
  - **The ⏳ button at the top right of the Upcoming card (PC1.4.13; it was in the Journal card's header until 2026-11-26) opens the "When do they show up?" window (PC1.4.14)**: every recurring thing with **−** and **+** for how many days ahead it shows (0 to 30), and
    **Use the usual** to put every one back to the numbers above. Kept on this PC (`calendar-emojis.json`).
  - **No dates are shown** — each row has the emoji, the title (with the small repeat symbol), "last done 7 days ago" in words (once it ever has been), how far off it is in words (**Today, Tomorrow, in 4 days, 2 days overdue**
    — overdue in red) and the tick. The round tick box at the left is gone.
  - **The tick is the app's neon ✓, at the right end of the row** — the same one as the Supplements and Skin care cards, which is now the **default tick for anything that needs one** (`NeonTick`, PC1.4.7.n.3). Pressing it marks the
    thing done on the selected day (today if that is still to come) and **sends a recurring thing on to its next date**, counted **from the day you did it** by its repeat (every 6 weeks, done on the 8th: six weeks after the 8th; a
    weekly one pinned to a weekday: the next such weekday), so it leaves the list until that gets close. A repeat the PC can't count (the phone's bare "Weekly") just leaves. **A line at the top of the list says what you ticked, with Undo
    (PC1.4.15)**; the Recurring row above ticks and un-ticks the same things on any day.
  - Rows are sorted by the day each is due (overdue first). (`logic/Journal.kt`: `upcomingShow`, `leadStrength`, `defaultLeadDays`, `dueLabel`, `nextDueDate`.)
- **Gone with the table:** the one-off events that are not on the Upcoming list (the phone lists an event 30 days ahead, a task 3) can now only be edited or deleted on the phone, and "Make it repeat" (the pen on a tick kept only here) has no way in from
  the card any more — its window and its tests are kept (`RepeatItDialog`), ready to be wired in somewhere else. Edit, delete, mark done and the emoji of everything on the Upcoming list are as before (the pen and emoji on each row).

### What the Selected day card listed (the table, PC1.4.6 — removed 2026-11-21; the repeat rules below still drive the month grid and the Upcoming list)
The table under the date comes from the phone's own data — its events and its Upcoming list — not from a list of its own, and the
month grid draws its emoji from the very same list, so the two always agree. Each row is an emoji, the title — followed by a small
**repeat symbol** (↻, a circle of arrow) if it comes round again, with how in its hover tip ("Repeats · Every week"); there is no
"Task · Every week" line under it any more, in this table or in the Upcoming card — and on the right when: an event's time or *All day*, a task's *Due* (or *Overdue* once its day
has passed), or *Done*. A day with nothing on it just says *Nothing scheduled*.
- **On its own day:** the events dated that day and the tasks due that day. An event the phone has completed shows as *Done*.
- **Repeating ones:** the phone only sends the *next* date of a repeating event or task, plus how it repeats ("Every week",
  "Every 14 days", "Every 2 months"…). The PC steps on from that date exactly as the phone does (from the previous date each time)
  and lists the item on every later date after today — **until you tick that occurrence off here**: from then on the repeats still to
  come count from the **day you ticked it done**. Change Bed Cover every 6 days, due 17 Oct but done on the 8th, has its shadow on the
  14th, 20th and 26th rather than the 10th, 16th and 22nd; done a day or two early, the next is that many days after the day it was
  really done; tap the tick again and the old count comes back. The phone isn't told (it has no way to complete a task for the PC), so
  its own date doesn't move. A smart day (below) is worked out from the same starting day. Nothing is shown for the weeks between an
  overdue item's due date and today: it stays on its due date until it is completed. A weekly task pinned to a weekday reaches the
  PC as just "Tuesday", without how many weeks apart, so it can't be worked out and shows only on its own date.
- **Ticked off here:** an item ticked in the **Upcoming** card moves to the day it was done (as *Done*, its emoji in full colour)
  and leaves its due date.
- **The small pen** at the right end of a row (here and in the **Upcoming** card) opens a window to change or delete that event
  or task *on the phone*, to give it an emoji, or to mark it done on a day (see *Mark as done* below). An event has its emoji, title, date (day/month/year; for a repeating one, the next time it happens),
  time (empty = all day) and repeat every N days (once that is a week or more it also has **Which day?**, see *Smart days* below); a task has its emoji, name, due date and repeat. **Save** sends the change to the
  phone, which checks it with its own rules and makes it with the code its own screens use — the same event or task is changed,
  never a copy, and its reminder, history and other settings are kept — and the desktop then re-syncs. **Delete** asks first, then
  deletes the event from the phone, or (a task) switches it off the way the phone's own Delete does: it stays in Manage Tasks there,
  with its history. Where the PC can't tell how an item repeats (a weekly task the phone sends as just "Tuesday", an event that
  isn't on the Upcoming list) the window says so and leaves the repeat as it is. A new title that another thing on the list already
  has is refused; renaming carries the emoji and the done tick to the new title. This needs the updated phone app (an older one
  answers that it is too old).
- **Mark as done** is the last part of every edit window: *Done on* a day (typed as day/month/year, with the weekday shown under it, or
  the **Today** / **Yesterday** buttons) and **Mark done**. Any day up to today works — the day it was really done, when the tick was
  forgotten — a day that hasn't come yet is refused. It does exactly what ticking the item in Upcoming on that day does: the item moves
  to that day, in full colour, and its row says *Done Mon 12 Oct*. Once done the part says so, with **Undo**. Kept on this PC only
  (the phone isn't told, see the last point below), so it works with the phone out of reach too.
- **Make it repeat — the pen on something done once.** A row that is only a tick kept on this PC, with nothing of that name on the
  phone's Upcoming list (a haircut had on Wed 4 Nov whose repeating event was deleted, say), has the same small pen. It opens
  **Make it repeat**: how often (**every 2 weeks** to start with; days or weeks, any number), **Next one due** (that long
  after the day it was done — change it by typing another day) and **Which day?** (**On a day off** to start with, or what that title
  already has). **Repeat it** adds an **all-day event** with that title to the phone that repeats every that-many days (the window says
  so), so the phone gets the plain date and repeat; the choice of day is kept here. It is an event, not a task, because the phone only
  puts a task in the Upcoming list it sends the PC once it is within **3 days** of its due date (an event: 30 days), so a task due a week or
  two ahead would not show on this PC at all until then — and the same goes for any task added with **Add task** for a day more than 3
  days away: it is on the phone, but this PC doesn't see it until it is 3 days off. The tick it was made from, and the title's emoji, are
  left as they are. It is refused while the phone's list already has something with that title (it is one item with its own repeat), it
  stays open, with the phone's reason, if the phone says no, and with the phone out of reach it is kept and shown at once.
- **Tap an emoji** in the table to choose or change it (kept on this PC, see below).

### Smart days for a repeating task or event
A task or event that repeats can land on the **best day for it** instead of the exact date, using the work times your phone shares (from Fourth
Better). Choose the day by tapping the **repeat symbol** (↻) on its row in the Upcoming list or the day's table, or in the **Which
day?** part of the Add task, Edit task and Edit event windows (it appears once the repeat is a week or more — for an event, once "Repeat every … days" is 7 or more). The choices:
- **On the date itself** (the default — nothing changes);
- **On a day off**; **On my first day off** (the first of a run of days off); **On my last day off** (the last one before I'm back at work);
- **The day before work** (any day when I work the next day); **On my last work day** (my final shift before days off);
  **On my first day back at work**; **On a work day**;
- **On a day I start early** (shift starts before 12:00); **On a day I start late** (12:00 or later).

How it works: each time the task comes round, it moves to the **first day of that kind from its date on, inside its own period** (a
week for "every week", two for "every 2 weeks", a month for "every month"…) — so it is never early and never runs into the next one.
If it is already late (its date has passed but its period hasn't), it is looked for from today on, not on a day that has gone. In the
Add / Edit windows a line says where the first one would land ("First one: Mon 19 Oct."). The work times only come out a few days or
weeks ahead, so when the rota isn't known that far (or there is no such day in the period) it **waits on its plain date** — nothing is
guessed — and the window and the symbol's hover tip say so. It then **moves to the right day by itself** as soon as the phone shares
the work times for those days (the day is worked out again every time the Calendar is drawn). Days outside the rota the phone has read
are neither work nor days off.
- **Only a repeat of a week or more** — a task, or an event that repeats every 7 or more days (the phone's repeating events step in
  days, so "every 14 days" qualifies). One-offs and repeats under 7 days ("every 3 days") keep their plain date: there is no room to
  move them. A repeat the PC can't read (a bare "Weekly" or weekday name) is treated as a week.
- **Kept on this PC only**, like the emoji and the done ticks (`calendar-emojis.json`). The phone knows nothing of it: it keeps its own
  plain date (and its own reminders on that date). The Upcoming list, the day table and the month grid all show the smart day; the done
  tick stays tied to the phone's date, so it still follows the right occurrence. Renaming a task or event carries its smart day;
  setting it not to repeat drops it. An event moved to its smart day keeps its time and still opens the phone's event with its pen.
- The symbol's hover tip says how it repeats, which kind of day it is set to and, if it moved, from when ("Repeats · Every 2 weeks · on a
  day off · moved from Fri 16 Oct · tap to choose the day").

### Emoji on events and tasks
The phone has no emoji for events or tasks, so the desktop keeps its own, **on this PC only** (`calendar-emojis.json`; nothing
is sent to the phone, and the title sent to the phone is exactly what you typed).
- **Choosing one.** Both forms have an **Emoji** box with a **＋** button beside it and, after it, the emoji you use most (one tap;
  tap the chosen one again to take it back). Type or paste an emoji into the box (Windows key + . opens Windows' own emoji panel),
  or press **＋** for the picker: a **search** box (by name — "hair", "dentist", "car"; each word typed must begin a word of the
  emoji's name), then **Frequently used** — the emoji typed into your phone's event titles, like the 🐠🚰 of a fish water change,
  plus the ones you've picked here, most used first — then about 190 emoji in groups to browse, and a box to type or paste any
  other. **No emoji** takes it back. Tapping a frequent emoji fills an empty title in with what you last used it for (✂️ →
  "Haircut"). The choice belongs to the *title* — "Haircut", whatever the capitals — so it shows on every haircut, past and to
  come. A title you never gave an emoji but typed one into (such as "HairCut, 🐠🚰") shows those.
- **On the Calendar** the day's events and tasks appear as emoji in the middle of its cell (up to three, then "+n"): **shaded**
  while still to do (drawn at 33.6% strength, `SHADED_EMOJI` in `CalendarPage.kt`: it was 32%, raised 5%), **full colour** once done (an event the phone marks completed is full colour too). An event with no emoji
  keeps its small square marker. Repeating events and tasks show on every date they fall on (see above).
- **In the Upcoming card** each item has its emoji (shaded until done), a tick, and a "＋" where it has none: tap the emoji to
  choose or change it. **The tick marks it done on the day selected on the Calendar** (today if that day is still to come) — so
  to log a haircut you had on Wednesday, select Wednesday and tick it. Its emoji then moves to that day in full colour (it
  leaves the due date it was waiting on); tick it again to take it back. The card says which day a tick will record.
- **Adding something that is already done:** for today or an earlier day the forms have an **Already done** box (ticked by
  default for an earlier day); it shows the event in full colour on that day.
- **One item per title.** Something is one item with its own repeat (or none), so the forms won't add it twice: if the title typed
  in **Add task** is already on the Upcoming list (whatever the capitals), the form says what is already there
  (event or task, how it repeats, next date) instead, and for today or an earlier day offers **Mark it done on <that day>** — the
  same as ticking it in Upcoming on that day. To make a separate thing, give it a different title. A duplicate added before this
  rule goes with **Edit → Delete** on its row.
- Done is kept on this PC only: the phone isn't told, so a repeating item you complete here is still due on the phone until you
  complete it there; once the phone moves it on, the PC shows the new date as to do again (a different occurrence).

## The scrolling month grid (2026-11-21)
The Calendar's month grid is **one long smooth scroll** of week rows (Monday to Sunday), from five years back to five years ahead (`ui/MonthScroll.kt`; the weeks are
PC1.2.1). Turn the **mouse wheel** over it and the weeks move a little at a time — not a row or a month at a time — down through the months (up goes back). The month name
in the title above it follows the scroll (it is the month most of the six rows in view belong to), and **Year** opens the Month Overview of that month's year.
- **At rest it looks as it always did:** the first week of the month (the week with the 1st) at the top and six rows filling the height. The **‹ ›** arrows and **Today**
  scroll back to a month's resting place — a month or so smoothly, a long way at once — and Today also picks today. Every day is drawn at full brightness now: the days of the
  month before and after that used to be dimmed in the first and last rows are real days of their own months, and the line below says where one ends.
- **The neon line** (a **white neon** at half brightness, the pale cold white of the glow round the boxes — it was electric blue from 2026-11-25 to 2026-11-26 and plain white before that; since 2026-11-25 its light fades away softly on both sides of a thin bright rim, like the glow round the other boxes, instead of in steps) marks where a **new month begins**: a neon staircase along the cell edges, since a week row usually holds the end of one month and the start of
  the next. If the 1st is a Monday it is one straight line across the top of that row; otherwise it runs along the top of the new month's days (to the right of the 1st), down the
  edge between the last day of the old month and the 1st, and along the bottom of the old month's days (to its left). It scrolls with the weeks.
- Everything in a day cell works wherever you scroll to: your work times, the evening code (the skin-care plan is worked out about three years ahead; further on there is no code),
  zinc and amino-acid marks, events and tasks as emoji, habit dots — and a click picks the day. Today keeps its red neon frame.
- Tests: `MonthScrollTest` (which week is which row, the month in view, where a month begins in a week) and `MonthScrollUiTest` (the staircase pixels, one notch moving less than a
  row, the title following, Today and the arrows, every day at full brightness); the Calendar tests that click cells at their resting places still pass unchanged.

## Work times and the Skin care routine
**Work times.** Each day in the month grid shows your shift (start over end, `OFF` on a day off); they also
shape the skin-care plan. They come from the phone, which reads them from the
Fourth Better rota app and sends them in the same encrypted snapshot as everything else (only the
start/end times and which days were read — nothing else from Fourth Better). A day the phone never
read shows no times rather than a wrong `OFF`.

**Skin care.** Products are for the **evenings only**; mornings stay light (just the CeraVe moisturiser).
- *Exfoliating nights:* the **Findley glycolic + Vitamin C** treatment and **The Ordinary Glycolic Acid 7%
  toner** are both glycolic acid, so they take turns and COUNT TOGETHER: at most 2 exfoliating nights in any
  week, at least 3 days apart, never back to back, never both on one night (AAD / Cleveland Clinic / Harvard
  Health: at most 2–3 a week; The Ordinary: don't combine the toner with other direct acids).
- *Blank nights:* the night after an exfoliating night is blank (nothing active), and so is the night after a
  serum night — about 3 blank nights in every 7, never 3 active nights in a row. Nobody publishes an exact
  number of rest nights; this is a cautious choice, not a medical standard.
- *Serum nights:* **The Ordinary Niacinamide 10% + Zinc 1%** and **Minimalist Vitamin C 10%** go round on the
  nights in between — niacinamide (**N**), Vitamin C (**C**), then **both together (NC), your heavier night** —
  and round again (Vitamin C is listed as a morning serum but kept to evenings, as asked). Every evening that has
  anything on ends with the **CeraVe Moisturising Cream**.
- *The sun decides the glycolic nights:* it is skipped the night before a shift that has you out between
  10:00 and 16:00 (including 30 minutes' travel each way) when tomorrow's UV is 3 or more, and also if
  tomorrow's work isn't known and the sun is strong. A day off, or a shift that misses the peak sun, is fine.
- *Sunscreen* isn't in your list, so the card only says when one would be worth it: the morning after
  glycolic and whenever UV is 3+ (glycolic raises sun sensitivity for up to a week — FDA).
- *Where you see it:* every day on the Calendar from when the routine began carries a small coloured code
  for that evening — **G** Findley glycolic, **T** glycolic toner, **N** niacinamide, **C** Vitamin C, **NC** both
  serums (**faded while it is only planned, solid once you tick it**; an earlier evening from after confirming
  began that you never ticked has **no code at all** — see *Ticking*, below); **no code = a blank rest night**. The **Skin care** card on the Calendar's left (**under the Supplements card** since 2026-11-21) is the
  schedule — **the last two nights, tonight and the next two evenings — round whichever day is selected on the Calendar** (tonight when the app opens; since 2026-11-29 the card follows the day you press, see "The selected day: quicker, smaller and lit from inside"; since 2026-11-26; it was last night + tonight + 4 more, and before 2026-11-21 the next 7 from today; **the two nights before are drawn smaller and at 75% brightness** so tonight and what is coming stand out; a routine that began today has no nights before yet), each as its day and what goes on (a rest night is a quiet "rest"), the selected day picked
  out — and where you tick an evening off (see *Ticking*) and, with the **pencil** just before the tick, change what an evening is
  (see *Choosing an evening's product*). The long version
  (work, **UV and °C**, the reason for each night, a scrolling **Evenings** list with its bar, **▲ ▼** and **Today**) is on
  the **Skin care page** in the top bar.
- *Ticking.* The routine is replayed from the day it began (remembered the first time it was looked at, in
  `skincare.json`). Each evening with something to do has a **tick** at the end of its row in the **Skin care** card — the same bare ✓ as the Supplements card's (dim white until you tick it, neon green with a soft glow once ticked; no circle round it; since 2026-11-21, it was a round one):
  the two nights before's and tonight's (a night still to come has none, and neither does a blank rest night, which has nothing to do).
  **Tick it once you've done it**; tap a ticked one to take the tick back. **No tick means you didn't do it** — there is no
  ✗ button. Tonight shows faded on the Calendar until it is ticked, and **if it is still unticked the next day it drops off
  the Calendar** and the plan is worked out again without it — so a glycolic night you skipped is not counted when the next
  one is spaced, and the evenings after it move. Last night (PC1.5.6) and the night before it (PC1.5.6.2) can still be ticked late from their own rows. An older evening can too: select its day on the Calendar and
  the card moves to it — its row is the middle one, with its own tick (PC1.5.6.1; the other older rows 1.5.6.1.n). Days from **before
  confirming began** (the first day this version ran, kept in `skincare.json`) are left as they were — counted as followed, a
  little softer — so your history doesn't vanish. What you saved in the version before this one is kept and still counts: a
  night you had said **✗** to is still not done (the Evenings list says **Skipped**), and the **Used** codes you recorded for
  what you really used instead still shape the plan — there is just nowhere on the PC to set either any more.
- *Skin care page* (top bar): the products you have and when each is used, a list of any other products
  you want to keep (listed only, never scheduled), the weather setting, and the same scrolling evenings list (30 earlier days, today, the
  next 14) with the reason for each coming evening.

**Weather / UV forecast (optional).** On the Skin care page, type your town and pick it from the matches. Then
the plan uses the real daily UV forecast and highest temperature in °C for it (the last 14 days and up to 16
ahead; refreshed when the app opens and every half hour if older than 3 hours) instead of a seasonal guess for
the UK — and without a town there is no temperature, only "UV low (a guess)". This is one of **two** things in the
app that use the internet (the other is the Jobs page's Gmail connection, below): the town name goes to Open-Meteo.com's search, then the town's coordinates
(rounded to about a kilometre) to its forecast — no account, nothing else. Until you pick a town nothing is
ever sent. "Use a different town / stop" forgets the town and the forecast. If the connection fails the last
forecast is kept (and trusted for 48 hours), then the seasonal estimate. Weather data by Open-Meteo.com (CC BY 4.0).

All of it is kept in `%APPDATA%\a2-desktop\skincare.json` (a copy of what the phone holds — see "Skin care and supplements on the phone" below) (ticks, newest 120 days, and your
extra products) and `weather.json` (town + last forecast); none of it is sent to the phone. General
information, not medical advice.

### Choosing an evening's product
The plan decides each evening by itself from your work and the sun, so an evening can change when those do. Every row of the **Skin care**
card has a small **pencil** just before its tick (rest nights and evenings still to come too). It opens a drop-down list: **Findley
glycolic, Glycolic toner, Niacinamide, Vitamin C, Vit C + Niacinamide, Rest night** (the current one is ticked ✓). Pick one and that
evening is set — **it stays as you chose** — and **the nights after it are planned again at once**: a chosen exfoliating night is followed
by a rest night and the next exfoliating night is spaced from it (and the two glycolic products take their turns); a chosen serum moves a
glycolic night to the next night it is due; a chosen rest night leaves the next one free. If the plan would have held back (the sun, work
tomorrow, too soon after the last one) the row's reason says so — it is your choice, made knowingly. **Follow the plan again** (shown once an
evening has a choice) takes it back. Choosing is **not** ticking: a chosen evening still needs its tick when you've done it, and an evening
you've already ticked is changed to what you say you really used, and stays ticked. The choice is part of the record the phone keeps, so the
phone's Skin care card (same pencil) shows the same thing and each side sees the other's choices.

**The order refreshes itself round what you change (2026-12-01, both apps).** Two things used to leave the order wrong after a change:
- **A choice on an evening that has already gone changed nothing.** The plan drops an evening nobody ticked (see *Ticking*), so picking a product for yesterday — a rest night you did put something on, or
  another product than planned — was ignored until you also ticked it, and the nights after it were still planned as if it hadn't happened. Now **a product picked for an evening that has gone is recorded as
  what you used**: it counts as done (ticked) at once and the nights after it are planned from it straight away. A *rest night* picked for a gone evening, and *Follow the plan again*, are plain choices as before.
  Tonight and the evenings still to come are still only *chosen* (they need their tick when done).
- **An evening you didn't choose didn't know about the ones you chose after it.** Now it is arranged round them: a **serum chosen for tomorrow** turns tonight into a **rest night** (the night before a product is
  blank, like the night after one), and an **exfoliating night chosen for tomorrow or the day after** leaves no room for another exfoliation tonight (the spacing). The row says why ("Rest night — you chose
  niacinamide for tomorrow, so nothing active tonight"). Evenings before today are history and never move; an evening you chose or ticked yourself is never rearranged.

### The gear, the "!" and taking a product off your list (2026-11-20)
- **The gear ⚙** at the right of the Skin care card's title (PC1.5.9) opens the **Skin care items** window (PC1.5.10). **Your products** lists the five the plan
  knows — the Findley glycolic + Vitamin C treatment, the Ordinary glycolic toner, niacinamide, Vitamin C and the CeraVe moisturiser — each with a **Remove**
  button. A removed product goes under **Taken off your list** with a **Put back** button, so nothing is lost.
- **What removing does:** the evening plan stops using it **from now on**, and the plan is worked out again at once everywhere — the card, the Calendar's G/T/N/C
  markers on the days, the Skin care page and the Kindle page. Only the *product* changes, not the spacing: without the Findley treatment every exfoliating
  night is the toner, on the same nights as before; without the toner they are all Findley; without niacinamide the Vitamin C goes on its nights and on the
  heavier night; without both exfoliants those nights are blank rest nights, and likewise without both serums; without the moisturiser it is just left off.
  Nothing already ticked or recorded is changed, and the pencil's list no longer offers an evening that needs a removed product. The Skin care page's
  "Your products" card stops listing it and says what was taken off (PC4.2.1).
- **PC only:** the list of removed products is kept in `skincare-removed.json` beside the record, in a file of its own — the phone's skin-care record is untouched
  and **the phone's own plan still has the product** (so the phone's card may still suggest it; the PC leaves it out).
- **Added by you** (in the same window): a name and what it is for, with a **Remove** — the same list as "Other products you have" on the Skin care page, and
  it is part of the record the phone keeps (so adding or removing needs the phone to be reachable; if it isn't, the window says so and nothing changes). They are
  **only listed** — the plan doesn't schedule them.
- **The "!"** after the name of each evening that has a product (PC1.5.11.n; none on a rest night) opens a window (PC1.5.12) saying what each product that evening
  puts on is and when it is used — the same words as the Skin care page's "Your products". It is the same small mark as beside each supplement.
- Reference numbers: PC1.5.9 the gear; PC1.5.10 the window with 1.5.10.1–5 Remove (Findley, toner, niacinamide, Vitamin C, moisturiser), 1.5.10.11–15 Put back,
  1.5.10.101… Remove for an added one, 1.5.10.31 / .32 / .33 the name box, the "what it's for" box and Add product, 1.5.10.99 Close; PC1.5.11.n the "!" on row n;
  PC1.5.12 its window (1.5.12.1 Close). The date column of the card's rows is a little narrower (78 dp) to make room for the "!".
- Code: `logic/SkinProducts.kt` (which evenings can happen, what they become, the plan without a product — plain functions, `SkinProductsTest`), `SkinCareStore.retire /
  restore / plan`, `ui/SkinCareDialogs.kt`, `ui/SkinProductInfo.kt` (the product texts, moved out of the Skin care page), `SkinCareItemsUiTest`. `SkinCare.kt` and
  `CareState.kt` (shared with the phone) were not changed: a removed product is applied to the plan afterwards.

## Dreams: Copy, Paste, Save
The three buttons sit side by side under the dream, as on the phone.
- **Copy** puts the dream on the clipboard in a fixed shape, so it can be corrected elsewhere (an AI,
  say) and brought back:

  ```
  Title: <title>

  Description:
  <description>
  ```
  Both labels are always there. The phone's Copy produces exactly the same text.
- **Paste** reads that shape back and fills the title and description. It also copes with an AI's
  reply (Markdown bold, a lead-in line, quotes round the title); plain text with no `Title:` goes
  into the field you were last in. If it would overwrite text it asks first, and an overwrite can be
  undone. An empty `Title:` never blanks the title you already have. Paste never saves.
- **Save dream** sends the dream to the phone. The phone checks that the dream is still the one the
  desktop was looking at (if it was changed on the phone since, it refuses and the desktop re-syncs —
  your text stays in the editor), saves it exactly as its own Save Dream button would, and answers
  with its own saved copy, which is what you then see. The phone needs Desktop link on (it is, by
  default) and to be on your Wi-Fi; if it can't be reached you get a message and nothing is lost. Only a dream's title and
  description can be sent — nothing else on the phone can be changed from here.

The save travels like everything else: signed with the pairing key, body encrypted, replay-proof,
local-network only (`POST /v1/dream`, see the phone project's `DesktopLinkServer`). The phone's
Desktop link page shows when the last dream was saved from the desktop. Demo data (no phone) keeps
a local "Save as draft" too.

## Skin care and supplements on the phone
The skin-care record (which evenings were ticked and what was used, the day the routine began, your extra products) and the supplements
record (the ticks, the choices on the card, the day ticking began) now live **on the phone**, so both apps show the same Skin care and
Supplements cards from the same data with the same planning code (`SkinCare.kt`, `Supplements.kt`, `WorkSchedule.kt` and `CareState.kt` are
identical copies in the phone project's `care/` package; the interop test fails if they drift).
- **On the phone** the two cards are under the Habits and Tasks sections of the Calendar page (DevId 0.23 Skin care, 0.24 Supplements): the
  same rows and ticks, fitted to the narrower screen; "More" on the Supplements card has the same choices.
- **Changes from either side reach the other.** A tick on the PC is sent to the phone (`/v1/care`, the same signed, encrypted link), which
  makes it and answers with the whole record; the PC shows what the phone answered. A tick on the phone shows on the PC the next time it
  syncs (within about 30 seconds). Every change *sets* a state rather than flipping one, so one that arrives twice does no harm.
- **Nothing already recorded is lost.** The first time this PC meets a phone that keeps the record, its own earlier record (`skincare.json`,
  `vitamins.json`) is folded into the phone's, once — after a copy of each file is kept as `…json.before-phone` — and `care-merged.txt`
  remembers it was done. Where both say something about the same day the phone's answer wins; the routine and ticking begin on the earlier of
  the two days; days only the PC knew come across.
- **If the phone can't be reached** a tick on the PC is still made: it shows on the card at once, waits (see *Changes made while the phone
  can't be reached*) and goes to the phone when it answers — the later change wins, for each evening and supplement, whichever side made
  it. Only the one-time joining of the PC's earlier record needs the phone. If the phone answers but says no, the card says so and the tick
  is not made. With a phone app that doesn't keep the record yet, the cards keep their own record on this PC exactly as before.
- **The sun** for the skin-care plan is the seasonal estimate on both. A forecast for a town (set on the PC's Skin care page) is still used
  by the PC only — the two would plan differently once a town is set; syncing the town is not built.

## Vitamins and supplements
The **Supplements** card in the Calendar's left column, under the Journal card (the Skin care card is under it; they were the other way round until 2026-11-21) — it was called Vitamins until it came to hold
creatine, fish oil, beef organs and amino acids as well — lists, for the selected day, **what to take and when**: Morning,
Midday, Evening, and Training for the amino acids, each with its amount, and a line saying when zinc (and the 4,000 IU vitamin
D softgel) is next on a day it isn't. It is also where you **tick off what you've taken**: each supplement ends with a **tick** — just a ✓ with no circle, dim until you have taken it and then lit **neon green** (see *Ticking what you've taken*, below) — and a bare **!** just before it, between the name and the tick. Each part of the day has its name in its own colour (nothing is shaded behind the group; the faint shades the groups had from 2026-11-19 were taken away on 2026-11-20, and so was the Take button) — **Morning** a pale gold, **Midday** (the afternoon) orange, **Evening** a periwinkle blue, **Around
training** a teal (PC1.8.11.1 to PC1.8.11.4) — so you can tell them apart at a glance. Only something over a published limit is called out; **More**
opens the rest (the day's **safety check**, the choices — zinc every day, the number of magnesium tablets, the 4,000 IU
softgel days and the beef organ capsules — and the notes). Its rows give each supplement's **name and time of day only** — never how many to take (the
amounts are still worked out and checked against the limits in "More"). The record lives on the phone, which shows the same card (see below); `vitamins.json` is this PC's copy.

**L-Theanine + Lemon Balm** (Lamberts L-Theanine with Lemon Balm Vegan) is on the card too, as an every-day **Evening** one (added
8 Nov 2026; the time of day was my choice — it is calming — and is one word to change). No dose is claimed, because the pack's isn't
known here (take it as the pack says), and nothing from it is counted in the safety check, since there is no NHS limit to measure it
against; "More" has a short note on it. Its tick is PC1.8.1.10. It has to be in the phone app as well (the two apps share the list,
and a test makes sure the two copies of `Supplements.kt` are identical). Until the phone app has it, the phone throws away a tick on
it — so the PC **keeps those ticks itself** (`heldHere` in `vitamins.json`, `VitaminStore.held`): when the phone's answer to a tick
doesn't hold it, the tick stays on the card anyway and can be tapped off again. The held ticks are offered to the phone again each time
the app starts and then at most every half hour, and are let go of as soon as the phone's record holds them (or says something else
about them — the phone wins). Only a tick the phone didn't take is ever held; every other supplement is the phone's record as before.

| Supplement | When | Days |
|---|---|---|
| Vitabiotics Ultra Vitamin D3 400 IU (10 µg) | Morning, with breakfast | October–March, every day **except** the 4,000 IU softgel days |
| Vitamin D 4,000 IU softgel ("Maximum Strength Vitamin D3", 100 µg) | Morning, with breakfast | October–March, **3 days a week** (Mon / Wed / Fri; the choice is 1–3 a week) — it takes the place of the 10 µg tablet that day, never both |
| Nutravita Vitamin K2 MK-7 200 µg | Morning, with breakfast | Every day, all year |
| Creatine 5 g | Morning (any time, same time daily) | Every day |
| Hirsch Organic Beef Organs (liver, kidney, heart) | Morning, with food | Every day — **3 capsules** (1.5 g), half the label's 6; the choice is 1–6 |
| Zipvit Zinc 25 mg (bisglycinate) | Midday, with lunch | 3 a week, never back to back — Mon / Wed / Fri while every dose is taken, then it moves (or every day if you switch it) |
| Solgar Magnesium with Vitamin B6 | Evening, with dinner | Every day — 1 tablet (or 2–3 if you choose) |
| Zipvit Omega 3 Fish Oil 2000 mg | Evening, with dinner | Every day — 1 serving of 2 softgels (660 mg EPA + 440 mg DHA) |
| Essential Amino Acids 2800 mg with BioPerine | Around training | Days a workout is recorded on your phone |

The check, per day, from the tablets only (not food), with where each limit comes from:
- **Vitamin D** — NHS: 10 µg (400 IU) a day in autumn/winter, and **not more than 100 µg (4,000 IU) a day** (too much over a
  long time can raise calcium in the body; anyone with a medical condition that may stop them taking this much should ask
  a doctor). The NHS page says nothing about combining products, so the two are **added up**: the 4,000 IU softgel is 100 µg,
  the whole limit in one softgel, and with the 10 µg tablet it would be 110 µg. So on a softgel day it **replaces** the
  tablet, and the check shows 100 µg as "at the limit" (amber), never over. Three days a week (Mon/Wed/Fri) averages about
  1,900 IU a day; the "4,000 IU softgel days a week" choice goes 1–3 and no higher. Like the tablet, it is October to March
  only. (An earlier note here wrongly credited the NHS with "don't take more than one vitamin D product"; it doesn't say that.)
- **Vitamin K2** — NHS (vitamin K): adults need about 1 µg for each kg of body weight a day, and **1 mg (1,000 µg) or less a
  day of supplements is unlikely to cause harm**; 200 µg is a fifth of that. That NHS page doesn't mention K2 or medicines,
  but vitamin K works against **warfarin**, and K2 labels warn about it: ask your clinic or GP first if you take warfarin or
  another blood thinner.
- **Omega-3 (EPA + DHA)** — EFSA (2012): no safety concern at up to **5 g a day** from supplements, and no upper limit set;
  the US FDA says **3 g**, which is what the check uses. A serving (2 softgels) is 1.1 g. Ask first if you take a blood
  thinner. Check your pack says *fish oil* rather than cod liver oil, which would add vitamin A and D that this doesn't count.
- **Vitamin A and copper (from the beef organs)** — NHS: **1.5 mg (1,500 µg) a day or less of vitamin A from food and
  supplements together** is unlikely to cause harm; liver (and liver products) no more than once a week; if you eat liver
  every week, no vitamin A supplements; avoid liver in pregnancy. NHS copper: **10 mg or less a day** from food, water and
  supplements. The organ capsules count 69 µg of vitamin A and 0.7 mg of copper at 3 capsules, 138 µg and 1.4 mg at the
  label's 6 — from Hirsch's liver-only label (see below). The check counts the capsules only, not liver you eat.
- **Zinc** 25 mg of 25 mg — NHS: no more than 25 mg a day from supplements (more can lower copper). One tablet is
  the whole limit, so by default it is three doses in any 7 days, never on back-to-back days (about 10.7 mg a day
  on average) rather than daily — Mon/Wed/Fri. A zinc dose that isn't ticked counts as missed, and the days after it are planned
  again (see *Ticking what you've taken*, below).
- **Magnesium** — NHS: 400 mg or less a day from supplements is unlikely to cause harm.
- **Vitamin B6** — NHS: no more than 10 mg a day from supplements (EFSA 2023: 12 mg from all sources).
- **Solgar tablet:** about 133 mg magnesium + 8.3 mg B6 per tablet (retailer listings; **check your own pack**). The
  UK label dose is 3 tablets = 400 mg magnesium (the limit) and **25 mg B6, two and a half times the NHS figure**, so
  the default is 1 tablet (8.3 mg B6). The "Magnesium + B6 tablets a day" choice shows the effect of 2 or 3 live.
- **Creatine** — usual dose 3–5 g; no harm found in healthy adults (ISSN); ask a doctor first with kidney/liver problems.

**The four newer products — what could and couldn't be confirmed (check your own packs).** The NHS pages above were read
directly; they show a last-reviewed date of August 2020.
- *Nutravita Vitamin K2 MK-7 200 µg*: 200 µg of K2 (MK-7) in 1 tablet, from the maker's page as quoted in search results (the
  retailer page blocked a direct read). Taken as one tablet a day.
- *"Vitamin D 4,000 IU, Maximum Strength Vitamin D3" softgel*: 4,000 IU from the listing's title only — its supplement panel and
  brand could not be read, and one softgel a day is assumed. If yours is a combined vitamin D **and** K2 softgel, or says
  anything different, the amounts here are wrong for it.
- *Zipvit Omega 3 Fish Oil 2000 mg*: a serving is 2 softgels = 2,000 mg fish oil with 660 mg EPA and 440 mg DHA, from the maker's
  page as quoted in a search (the page itself was rate-limited when read).
- *Hirsch Organic Beef Organs*: 500 mg capsules, serving suggested at up to 6 a day (3 g), starting with 1–2 and building up. The
  organ-mix page could not be read, so the vitamin A (138 µg RE), copper (1.4 mg) and iron (0.5 mg) per 6 capsules are from
  Hirsch's **liver-only** label, and the mix has less liver, so they are a ceiling. It starts at half the label serving.
- **BioPerine** (black-pepper extract) can raise how much of other things taken with it is absorbed, medicines
  included — keep it away from the zinc, and ask a pharmacist if you take any medicine.

Amounts are green (well within), amber (at or close to the limit — 80% or more) or red (over). General information
from the NHS and the sports-nutrition literature, not medical advice.

### On the Calendar's days
Only the supplements that are **not every day** get a mark on the month grid's day cells, a small outlined chip
in the lower-left corner, above the habit dots (the same idea as the skin-care letters at the lower right):
- **Zn** — a zinc day: **solid** once ticked, **faded** while it is still to come or today and not ticked yet, a little softer
  on a day from before ticking began (it counted as taken then), and **gone** from a day that passed with no tick. It starts as
  Monday, Wednesday and Friday (every day, from today on, if you switch "Zinc every day" on) and moves on from a dose that was missed.
- **AA** — amino acids: days a workout is recorded on your phone (so it appears after the workout, not before); it follows
  the same rule: faded until ticked, gone from a day that passed with no tick.

Creatine, vitamin K2, the beef organs, magnesium + B6, the omega-3, the L-theanine with lemon balm and, October to March, vitamin D are every day, so they are not
marked on each cell; the 4,000 IU softgel days aren't marked either (the Supplements card says which they are).
The cell is skipped when it is too short or its work times take two lines.

## Adding your own supplements (+) and the ! popups

On the **Supplements** card (Calendar, left column):

- **+ (top right of the card, PC1.8.6)** opens a window to add a vitamin or supplement by its **name** and **how much of it you take a day**. Type
  a name (Mimi recognises 24 vitamins and minerals — C, E, B1/B2/B5/B6/B12, folic acid, biotin, iron, calcium, iodine, selenium, manganese,
  chromium, beta-carotene, D, K, A, magnesium, zinc, copper, omega-3, creatine) or press a quick-add choice. Under **What Mimi works out**
  (PC1.8.9.6) it shows, before anything is added: how many doses (an amount over the most worth taking at once — vitamin C and calcium 500 mg —
  is split into two or three), **when** each dose goes (morning, midday, evening, around what is already in the day, keeping iron, calcium and
  zinc at different meals), whether to take it with food, and where the **day's total** stands against the NHS limit **with everything else
  you take counted in** (so zinc from a new supplement adds to the zinc tablet). You can choose the number of doses and the time yourself.
  Something Mimi doesn't recognise is added with no limit to check, in the morning, at the amount you typed. Each dose gets its own tick
  (PC1.8.1.101, 102 …; a second dose PC1.8.1.101.1) and counts from the day it was added.
- **Four starting entries** (two more on 2026-11-24, below) are quick-add choices and are put in your list by the app itself, once each, the first time a version that has them
  runs (an update that brings a new one adds just that one; move it with the ! popup, or remove it — a removed one stays removed):
  - **Wellman Original** (Vitabiotics men's multivitamin, 1 tablet a day), taken with breakfast. Its amounts come from one retailer's listing of
    the pack: check your own.
  - **Ashwagandha KSM-66** ("9000 mg (15:1), 5% withanolides, 1 vegan capsule a day"), taken **in the evening with a meal** — it can make people
    drowsy and adds to the calming L-theanine, lemon balm and magnesium already there. A 15:1 extract is 15 g of root per gram, so 9,000 mg is
    about **600 mg of extract (about 30 mg of withanolides)** — worked out from the pack's wording, so check your pack. **It has no row in the safety
    check, on purpose: there is no limit to check it against** — the UK Food Standards Agency says no safe level has been established and advises
    anyone pregnant or with a liver condition to avoid it; it can raise thyroid hormone levels; Denmark banned it in 2023. The ! popup says all this,
    what the trials found (lower stress and morning cortisol, modest better sleep, strength/testosterone in small and partly maker-funded studies)
    and when to stop and see a doctor (yellow skin or eyes, dark urine, itching). Typing "ashwagandha", "withania" or "KSM-66" in the + window is
    recognised too. **Its B6 (9 mg) and zinc (15 mg) add to your Magnesium + B6 and Zinc tablets, and its vitamin D (10 µg) to the
  4,000 IU softgel on softgel days — together they go over the NHS limits (B6 10 mg, zinc 25 mg, vitamin D 100 µg), which the card's red
  "Over the limit" line and the safety check under More now say.**
  - **Clove water** (morning) and **Chewed clove** (evening) — your home routine, so the card is now more than tablets: whole cloves left in a glass of **cold water
    overnight** and drunk in the morning, and a clove **chewed in the evening**. You said you can take **up to three cloves a day** in all; Mimi doesn't split that
    for you or count it — **no limit exists to check cloves against, so nothing from them is in the safety check**, and the ! popups say the three-a-day is your own
    figure, not a published limit. Each has its tick and its ! like any other row. The popups also say what is and isn't known (traditional use; few human trials),
    that **eugenol can slow blood clotting** (ask a pharmacist or doctor first on a blood thinner or before surgery), to **keep to whole cloves** (clove oil and large
    amounts of powder can harm the liver) and to ask first if pregnant or breastfeeding.
  - **Chopped garlic** and **Cayenne powder** (2026-11-26) — each is its **own evening row** with its own tick and !, not part of the creatine's shot (you said they belong
    on their own in the evening). Like the cloves they have no limit to check against, so **nothing from them is in the safety check** and Mimi sets no amount: start with
    a pinch of cayenne, take the garlic as you normally do. The popups say what is and isn't known (garlic: a small, modest effect on blood pressure and cholesterol in
    trials; cayenne: a small effect on appetite and calories burned, uncertain), that chopped garlic should **stand about ten minutes** so its allicin forms, that **both can
    upset the stomach and worsen reflux or heartburn**, and to ask a pharmacist first on a **blood thinner** (and, for garlic, the HIV medicine saquinavir; for cayenne,
    theophylline). They start from today on your real list; remove either with the ! popup and it stays gone.
- **"Taken with" line (2026-11-24, PC1.8.10.5)** — a small dim line under a supplement's name on the card ("with a glass of water"). A line that is already labelled
  (it has a colon) is shown **as written**. The app puts one on the **Creatine** row once, for your morning shot: **"Morning shot: apple cider vinegar, turmeric,
  creatine"** (2026-11-26; it first said "apple cider vinegar shot, turmeric, cayenne powder, chopped garlic" — the cayenne and garlic are rows of their own now, and an
  existing line that you never changed is swapped for the new one; one you edited or cleared is left alone). Creatine keeps its one tick: ticking it is taking the shot.
  Press the ! beside any supplement and the **Taken with** box under "Why I take it" changes or clears it (clear it and it stays cleared). The popup then adds **notes
  about what is in the line** for vinegar (dilute it, protect your teeth; ask first on diabetes medicine, a diuretic or digoxin), turmeric, cayenne (reflux, start with a
  pinch) and garlic (stomach, blood thinners, let it stand ten minutes), a note when vinegar, cayenne and raw garlic are together on an empty stomach, and that none of them is
  counted in the safety check. Words it doesn't recognise get no note. Kept on this PC (`alongside` in `my-supplements.json`), removed with its supplement.
- **! at the end of each supplement's row (PC1.8.7.n)** — just the mark, no circle round it (until 2026-11-19 it was in a ring right after the name; from 2026-11-20 it sits between the name and the tick),
  as close to the card's right side as it goes — opens a popup: what it is, **why it's taken**, **other benefits** and **good to know**, plus a box for
  **your own reason** (PC1.8.10.1, kept on this PC as you type). For something you added it also shows your dose and where it stands against the
  limit, lets a one-dose supplement move to another time of day (PC1.8.10.2) and has **Remove from my list** (PC1.8.10.3; press twice — its
  ticks and note go with it). The wording follows the NHS pages and EFSA-authorised claims and says where evidence is weak; it is general
  information, not medical advice. It doesn't know *why you* take each one — that is the box.
- **Long names:** a whole shop title pasted as a name ("Ashwagandha KSM 66® 9000 mg (15:1), Organic Root Extract with 5% …") shows on the card as
  what comes before its first comma, cut at a space after about 30 characters ("Ashwagandha KSM 66® 9000 mg…"); the ! popup always shows the whole name.
- What you add, tick and write is kept on this PC, in `my-supplements.json` in `%APPDATA%\a2-desktop`. **Since 2026-12-01 the supplements you add, and which of their doses you tick, are the phone's too** (see "Supplements added with + are one list on both apps" below, once the new phone app is installed); your own notes, the "taken with" lines and the ! popups stay on this PC (before that the phone kept just the ten
  built-in supplements and didn't see these). The `--demo` mode starts with nothing added and writes nothing.
- Code: `logic/SupplementCatalog.kt` (limits, units, times), `logic/CustomSupplements.kt` (the model, Wellman, the combined check and the
  preview), `logic/SupplementInfo.kt` (the popup texts), `data/CustomSupplementStore.kt`, `ui/SupplementDialogs.kt`. `logic/Supplements.kt` is
  shared with the phone and was not touched. Tests: `SupplementCatalogTest`, `CustomSupplementStoreTest`, `SupplementInfoTest`, `SupplementsUiTest` (which
  also covers the bare ! before the tick, the neon-green tick and the coloured time-of-day names) and `SupplementsCardTextTest`.

## Supplements added with + are one list on both apps (2026-12-01)

You asked for the supplements you add on the PC (Wellman, Clove water, Ashwagandha …) to be on the phone, and the ones you add on the phone to be on the PC: the same app, the same profile. They are now ONE list.

- **On the phone** the Supplements drop-down has a **+ (0.24.13)** beside the ⚙. It opens the cards' settings window (0.34) on its Supplements tab, where a new part, **Added by you (0.34.40)**, lists what has been added (each with **Remove**, 0.34.111 and up, `.1`; a one-dose one also has its time of day to move it to, `.2`–`.5`) and has a form: the name (0.34.41), how many doses a day, 1 to 3 (0.34.42.n), the time of day of each dose (0.34.43.dose.time) and **Add supplement** (0.34.44). Each dose gets its own tick in the Supplements list, it counts from the day it was added, and the Vitality card counts its doses like any other (the same points rules as the PC).
- **How it travels.** The supplements you added, and which of their doses you ticked, are part of the care record the phone keeps (the same record as the skin care and the ten built-in supplements). So they travel the way those ticks always did: the phone's record is the truth, the PC shows it and sends its changes (kept, shown at once and sent later if the phone is out of reach), and when both sides changed the same thing, the later change wins. The three new changes are `vit.addedSet` (add, or replace one — a new time of day), `vit.addedRemove` and `vit.addedTake` (tick or un-tick one dose). The PC hands out the ids `c1, c2 …`, the phone `p1, p2 …`, so they never clash; in Reference mode a PC one's badges are numbered 101, 102 … and a phone one's 201, 202 … so no two share a badge.
- **The first time** a phone that keeps them is connected, this PC's own list is handed over: every supplement the phone does not have and every tick it does not hold is sent, once, after a copy of the file is kept (`my-supplements.json.before-phone`). If the phone says no (or the request can't be made) nothing is lost and the next contact starts again; the Supplements card then shows the reason in red. From then on the PC's list IS the phone's: one removed on the phone goes from the PC (and is not put back), one added on the phone shows here. The hand-over is remembered per phone (by its device name, in `my-supplements.json`), so a different phone that is paired later gets this list handed over rather than wiping it.
- **A change made here is held on top of the phone's record** until the record shows it (or about a minute and a half has passed), so a record that was already on its way can't undo what you just did.
- **Stays on the PC only:** your own "why I take it" notes, the "taken with" lines, the ! popups, and what an added supplement is made of for the safety check (a supplement added on the phone has no contents there, so it adds nothing to the check).
- **An older phone app** doesn't announce the feature `supplements.added`, so the PC keeps its list to itself, exactly as before. **Install the new phone app and the hand-over happens at the next contact** (open Mimi on the PC with the phone on the same Wi-Fi).
- Code: `logic/AddedSupplements.kt` (a copy of the phone's `care/AddedSupplements.kt`), `CareState.kt` (both apps), `link/LinkProtocol.kt` (both), `data/CustomSupplementStore.kt` (`followPhone`, `applyRemote`) and `ui/App.kt`; on the phone `ui/calendar/CardSettingsDialog.kt` (`AddedSupplementsPart`), `CareCards.kt` and `SectionsContent.kt`. Tests: `AddedSupplementsTest`, `CustomSupplementSyncTest`, two end-to-end tests in `CalendarEditsUiTest`, `PhoneCalendarSectionsTest` (the +) and, on the phone, `AddedSupplementsPhoneTest`.

## The activity log and the error log

Mimi keeps two plain-text logs, on this PC only, in `%APPDATA%\a2-desktop`, so that a problem in the packaged app (which has no console) and
the way the app is used can be looked at afterwards:

- **`activity.log`** — one line per event: `2026-11-16T21:50:30.123 WARN sync phone unreachable: … waiting=2`. It records
  - **starts and exits**, and whether the last run was **closed properly**: while Mimi runs there is a small `running.marker` file (kept
    fresh every half minute); a normal exit deletes it, so a marker found at the next start means the last run ended some other way — a crash,
    a freeze that was killed, the PC switched off — and the log says when the app was last seen alive. (`install.bat` closes Mimi on purpose and
    clears the marker first, so updating is not reported as a crash.)
  - **freezes**: a watchdog asks the window's thread to answer once a second; if it hasn't for 3 seconds the log gets a `freeze` line with the
    top of that thread's stack (where it was stuck), another every 10 s while it lasts, and a `freeze-ended` line with the total.
  - **a stuck exit** (2026-11-30): when Windows shuts down, restarts or logs off it tells Mimi to close; Mimi writes `exit clean`, and a small guard
    thread then makes sure the program really ends — **3 seconds later at the most**. On 21 Nov, 22 Nov and 30 Nov Mimi had stayed running for a minute
    or two after `exit clean` (its window's thread stuck in a Windows call while the desktop was being taken down, and Java's own shutdown waiting on it),
    which made Windows wait for it ("this app is preventing shutdown") and, on 30 Nov, give the shutdown up after a minute. If the guard has to step in the log says
    `WARN exit still running after the shutdown hooks, ending it`, with the threads the exit was waiting on underneath. Code: `ExitGuard` in `diag/Diagnostics.kt`.
  - **the phone link**: when the phone stops answering (with the reason, the phone's address left out, and how many changes are waiting), a
    reminder every 15 minutes while it stays away, and when it answers again (how long it was away, how many tries). Not one line per attempt.
    Slow syncs (over 5 s) are noted.
  - **errors** (one line each; the full stack trace is in `crash.log`) — including a save of any data file that failed, which used to pass
    silently — and **memory nearly full** (85%+).
  - **how it is used**: which **page** is opened and when, and a few **features** (the day-off panel, the + supplement window, a ! popup). Names
    only: it never records what you type or store — no titles, dream text, notes, e-mail or job names, and never the pairing key.
  The file is trimmed when it passes ~1 MB. The `--demo` mode writes nothing. Code: `diag/AppLog.kt`, `diag/Diagnostics.kt`; tests: `DiagnosticsTest`.
- **`crash.log`** — the full stack trace of anything uncaught (and of errors the app handled but wants remembered).

**Reading them:** `scripts\log-report.ps1` (`-Days 30` for longer) sums both up — runs and proper exits, errors by kind, freezes and where they
stuck, how often the phone went away and why, the pages and features used (and the ones never opened), and how old the phone data is. Claude
runs it at the start of each new piece of work on Mimi and reports what stands out and what could be improved.

## The starry-snow background

Behind every page of Mimi — on the PC and on the phone — **small stars and snow drift slowly across the black**, with a gentle sideways sway and a
soft twinkle, each with a faint glow round it (the same pale, slightly cold white as the glow round the cards; it shows faintly through the glass
cards too). It is deliberately slow: the quickest flake takes about half a minute to cross the screen, the little stars barely move.

- **One file on both apps:** `StarfieldBackground.kt` (desktop: `ui/`; phone: `ui/theme/`), identical but for the package line — a test
  (`StarfieldParityTest`) fails if the two ever differ. The motion is plain maths of the time ([`starX`/`starY`/`starAlpha`]) over stars made once from a
  fixed seed, so it is the same every launch and is unit-tested (`StarfieldTest` on both sides).
- **How many:** one star for every ~6,000 dp² of screen, at least 30 and at most 140 — about 48 on a phone, 140 in the PC window.
- **Cost kept low:** the clock ticks 24 times a second (not every frame) and only the stars are redrawn, and nothing moves while the app is not on screen.
  **On the phone the stars ALWAYS drift (2026-11-27).** Until then `MainActivity` asked Android whether battery saver was on (and whether animations were
  switched off) and, if so, froze them — and battery saver is on all the time on the user's phone, so the stars looked broken. `MainActivity` no longer asks
  either question (`StarfieldTest.theAppNeverFreezesTheStarsForBatterySaverOrAnimationSettings` reads its source and fails if it ever does again). The page
  backgrounds on the phone are transparent for this (the theme's `background`), with the black and the stars drawn once behind the whole app in `MainActivity`.
- **Tests:** the PC's tests switch it off (`a2desktop.stars=off` in `build.gradle.kts`), because they compare pictures that must not move.
  There is no switch for it in the apps themselves yet.

## Snowy-white glow around the boxes

Every card (anything drawn with `GlassCard` / `GlassSurface`, on every page) has a soft **snowy-white neon glow on the OUTSIDE only** — the same
kind of halo as the red neon on today's Calendar cell, but white, and the part that would fall inside the box is cut away so the card itself
looks exactly as before. Its brightness is the one number `WHITE_GLOW_BRIGHTNESS` in `theme/Theme.kt` (0.25 = 25%; 0 turns it off; the glow is
drawn at full strength into a layer shown at that fraction, like `NEON_BRIGHTNESS` for the red). The Calendar's day cells, the list rows on the Gym
and Dreams pages and the buttons are not cards and have no glow. Tests: `WhiteGlowTest`.

## Ticking what you've taken, and where each thing is filled in
The Daily Check-in that sat under the month grid was removed. What replaced each part:
- **Skin care** is ticked in the **Skin care** card (above): a tick = done, no tick = not done, and the plan moves on.
- **Habits** are recorded from the **Journal** card (top of the left-hand column since 2026-11-26; it was the Tasks card, second in the right-hand column, under the Habits information), under the day's table, as emojis
  (tap to record on that day, tap again to clear). With the phone's data this goes to the phone.
- **Supplements** are ticked in the **Supplements** card, as you take them through the day: each supplement listed for the
  selected day ends with a **tick** (PC1.8.1.n) — a plain ✓ with no circle round it; tap it when you've
  taken it and it lights up **neon green**, and tap again to take it back. (A **Take** button, PC1.8.8.n, was beside it from 2026-11-19 to 2026-11-20 and was removed — the tick is enough; that number is retired.) Today and earlier days
  can be ticked (a day you forgot can be ticked late — select it on the Calendar); a day still to come has no ticks, and
  nothing is ever recorded for it.
  - **No tick means not taken.** From the day ticking began (the first day this version ran, remembered in `vitamins.json`),
    something unticked is "to take" while its day is still going, and counts as **not taken** once the day has passed — and
    zinc is planned again around a missed dose, like a skipped skin-care night. The Calendar's **Zn** and **AA** marks follow:
    faded until ticked, gone from a day that passed with no tick.
  - **The days before ticking began are left as they were**: every supplement the plan had on them still counts as taken (shown
    as a soft green ✓ you can tap to tick), so your history and the old Zn marks don't change. The same goes for the answers
    saved in `vitamins.json` before — a vitamin ticked, or said not taken, on a day still counts.
  - The safety check counts what the plan has for the day, not what has been ticked.

Skin-care answers and supplement ticks are kept on the phone (the PC's `skincare.json` and `vitamins.json` are copies), as are the habits.

## Month Overview (the phone's page 0.7)
Click the **month's name** at the top of the Calendar — or the **Year** button beside Today — and the Calendar page
becomes the whole year as one table, like the phone's page 0.7: a column for each month (Jan–Dec), a row for each
date (1–31), thin light grid lines between them. A day's square holds a **band in the colour of every
calendar-linked habit recorded that day**, side by side when there are several (so a streak + Gym day is half blue,
half yellow); a day with nothing recorded, a future day, and a date that doesn't exist in that month (30 February)
stay empty. The days are the same ones the Calendar shows, including the automatic streak days. Habits set to "no
dot" on the phone are not painted here either.
- **Neon squares (2026-11-29, both apps):** a day's square is no longer a flat block of colour but **one neon tube round a see-through middle** — a thin crisp tube along the edge with a white-hot hairline inside it (the same make-up as the habit lines on the Calendar's days),
  soft light falling **inwards** from it (ten fine strokes, 60% at the tube, fading to nothing about 7 dp in — `YEAR_NEON_HAZE`) and a hair of glow in the clear space outside it. **The middle is transparent** (the first version filled each band with a dim body and a sheen; that was taken out the same
  evening). **A day with several habits is ONE tube, not one per habit:** its colour runs along the way round from the first habit's to the next's, each habit holding its own colour in the middle of its share and blending into the next over a stretch round where they meet (`yearTubeStops`, `YEAR_NEON_BLEND`) — there is
  no gap and no black line between them (the first version drew each habit its own tube with a dark gap in the middle). The colours are the habits' own and the layout is exactly as it was. It is ONE file carried by both apps (`ui/YearNeon.kt` on the PC, `ui/calendar/YearNeon.kt` on the phone — the interop
  test fails if the two drift), plain Compose drawing with no blur filters, so it looks the same on every phone. The numbers are white with a glow in their habit's colour, each in the middle of its habit's share of the width.
  **The middle (2026-11-30, "the neon lights are looking good — add multiple lines inside each, or a slight, very transparent shade of the colour"):** the see-through middle now holds **a very faint wash of the habit's colour**
  (`YEAR_NEON_TINT`, 9%, in every square on both apps — several habits run through it the same way as the tube) and, where the square is wide enough, **two thin neon lines at each end** (`YearMiddle`: `linesPerSide` 2, the first 5 dp in from the tube and
  5.5 dp apart, 55% as bright as the tube with a white-hot hairline, in the colour of whichever habit is at their place). The lines never stand within 9.5 dp of the middle (that is the room a number takes), so **on the phone's narrow squares there are
  none** — two bars either side of a digit looked like a pause button — and it gets the wash alone; the PC's wide squares get both. `yearLineOffsets(widthDp, middle)` says where they go (unit-tested); the look is one set of constants at the top of `YearNeon.kt`.
- **The small numbers — the phone's rule, for every habit (fixed 2026-11-29; before, the PC numbered only the streak habit's runs and printed a 1 the phone never does):** the **streak habit's last square of every run** shows
  how many days in a row that run lasted (the run's days before 1 January count too, so a streak from December that ends in March shows its whole length, and a run that carries on into the next year gets its number in that
  year); on **every other habit's square** the number is **how many days since that habit's previous time** (11 September to 26 October is 45), whatever other habits did in between. The very first time a habit was ever
  recorded has no number, and **a 1 is never printed** (a streak of one day, or a habit repeated the very next day). Each number sits in its own habit's band. It is the phone's own function
  (`habitOverviewNumbers`, `ui/OverviewNumbers.kt` — the same file in both apps), worked out from this PC's copy of the phone's records (`DesktopStore.recordedDatesPerHabit`), and the interop parity test checks the PC against the phone's real
  output on awkward data sets. (Before the fix the PC showed only the streak habit's runs, some of them 1s, and so fewer numbers than the phone; both now show the same ones.)
  The key under the table says what the numbers mean.
- **‹ / ›** step the year, **This year** jumps back, **Back to calendar** returns to the month you were on
  (the phone's tap-for-Life-in-Months is the **Life** page in the top bar instead).
- **Pointing at a day** with the mouse reads it out in the header ("Mon 12 Oct 2026 — 🔥 Daily streak") and outlines
  its square; a **colour key** under the table names each habit's colour. The table is view-only and resizes with
  the window (the date numbers shrink to stay inside at the smallest size).
- Dev numbers: PC1.9 header (1.9.1 previous year, 1.9.2 This year, 1.9.3 next year, 1.9.4 Back), PC1.10 the table,
  PC1.11 the colour key; the Year button on the Calendar is PC1.1.1.

## Jobs (this PC only)

The **Jobs** page keeps track of the jobs you are applying for. It needs no phone and nothing here is sent to the phone.

**Where the jobs come from.** Your folder `Documents\1. Work\1. Jobs Applying to now` — one folder per job, as you already keep it. A
folder inside `0. Rejected` or `0.0. Interview Stage` (and their `Round N` shelves) carries that status as a hint; a leading number (`2. `)
or an `X ` is dropped from the name; a job's own files are never searched. A job is known by its name alone, so moving its folder to
Rejected, or renumbering it, keeps everything said about it. Nothing in your folders is ever moved, renamed or changed — when the emails
and the folder disagree the page says so ("Emails say unsuccessful — the folder isn't in 0. Rejected yet.") and leaves the moving to you.
**Open jobs folder** opens it in Explorer.

**One list, newest application first.** Whatever page is showing, Mimi looks at the jobs folder again every 5 seconds (nothing is
redrawn when nothing changed), so a job folder you add turns up on the Jobs page by itself, flagged **NEW** for three days. **There is one
table, "Your jobs" (PC7.8)**, holding every folder in `1. Jobs Applying to now` *and* every application Mimi finds in your email that has no
folder, **in the order you applied, the most recent first** — so job **1** is the newest and **the numbers move**: a job's number is its place in
that list, so a newer application takes 1 and pushes the others down, and deleting a job closes the gap. *When* you applied is, in order of
preference: the first email that says so (the earliest mail you sent about it, or the employer's first acknowledgement); failing that the
earliest email of any kind about it (a job whose only email is an interview invitation, say); failing that **when its folder was made**. A job
with no date at all comes last, and jobs from the same day are ordered by name. **The one exception (2026-11-18):** a job that came to nothing — its status is **Unsuccessful** — and was applied for **more than a month ago** (a calendar month: on 18 December, before 18 November) is filed **right at the very bottom**, below even the undated jobs and in the same newest-first order among themselves; jobs that are going somewhere — Applied, Interview, **Offer, Accepted** — stay up with the rest however old they are, and an Unsuccessful job from the last month or with no known date stays where its date puts it. The numbers follow the new places, and a job moves down by itself on the day it turns a month old (the folder watch re-sorts every few seconds). Beside each title is its status — what its emails say, else what
its folder says, else **No email yet**. (Earlier versions numbered folders once and kept the numbers for good, and lettered the email-only jobs
A, B, C in a second table; that is gone — the old numbers in `jobs.json` are no longer used. Your folders are never touched.)

**What the emails say.** Each email that is about an application is boiled down to one of: *You applied* (mail you sent), *Application
received*, *Interview*, *Offer* or *Rejection*, by plain wording rules (`logic/JobTracker.kt`, `classifyEmail`) — e.g. "we regret to
inform you", "not been successful", "will not be progressing", "invite you to an interview", "pleased to offer you". A sentence inside an
"if …" ("*if* you are shortlisted for interview we will be in touch") is small print and is ignored; an offer beats a rejection beats an
interview beats an acknowledgement; your own replies can only ever mean "you applied". The job's status is its newest rejection,
interview or offer — otherwise *Applied* if there is an acknowledgement — otherwise what its folder says — otherwise *No email yet*. Next
to each job the **Why** column shows the sentence that decided it, so you can see for yourself and correct it. An email is matched to a job
by the words of the folder's name (an employer's name is usually enough, two such words or most of the name); if two jobs fit equally
well it is not guessed, and an application no folder matches gets a row of its own, marked "From the email of …" (see "Names, and the same
job only once" below). The **stage boxes** (next paragraph) show where it stands. The status you used to see as "Rejected" is called **Unsuccessful** (what employers write: "not been successful"); the email kind in the *Latest email* column is still "Rejection", and your own folder is still called `0. Rejected` — the page says "In the Rejected folder" because that is its name. **Accepted** is the status for a job you got: it is a box between Offer and Unsuccessful (and a filter chip; the header says "1 accepted"), and **only you can light it** — no email's wording means "I accepted", so the emails alone never give it, and what they say is still shown beside it ("Set by you — the emails say interview").

**The stage boxes — how far each job got.** Instead of one status word, every job has five boxes: **Applied, Interview, Offer, Accepted,
Unsuccessful**. A box is **lit** (in its colour) if the job went through that stage and **dim** if it did not, so you can see the whole journey:
a job that reached the interview and then went unsuccessful shows *Applied, Interview* and *Unsuccessful* lit and *Offer* and *Accepted* dim.
The emails and the folder light them: **Applied** once any email is about it; **Interview** if an email invited you (and it stays lit even if the
job later ended unsuccessful); **Offer** if an email offered; **Unsuccessful** if the newest verdict email is a rejection (or, with no email at all,
the job's folder is in `0. Rejected`; a folder in `0.0. Interview Stage` with no email lights Interview). An interview or offer email *after* a
rejection means it is not unsuccessful (the newest verdict wins, as before). **Accepted** is only ever lit by you — no email says "I took it" — and
lights Offer too. **Click any box to light or dim it**: your click is kept, wins over the emails, and shows as "Set by you ✎" with what the emails
say beside it. A later stage lights the earlier ones unless you dimmed them (Unsuccessful and Accepted mean you applied; Accepted means you had
the offer). The small **⋯** at the end of the boxes has **Use what the emails say** (takes back all your clicks on that job, once you have made
some) and **Hide this job**. The old "Set to Applied / Interview / Offer / Accepted / Unsuccessful" menu is gone — the boxes do it — and a choice
you made with it before still means exactly what it said. The header, the filter chips and the summary count each job once, by where it ended: Accepted,
else Unsuccessful, else Offer, Interview, Applied, or "No email yet" when nothing is lit.
**Changing many jobs at once — the tick boxes.** Every job has a **tick box** at the left, beside its number, and the table's header has a
**select-all box** (it ticks every job shown, shows a dash when only some are ticked, and clears them when all are). To tick a
run of jobs **press on one box and drag down (or up) over the others**: they all take the state the first one was given, so starting on an
unticked box ticks the whole run and starting on a ticked box unticks it, and moving back the way you came gives the boxes back as they were.
**Shift + press** a box to tick everything from the last box you pressed to this one — handy for rows beyond the screen (the mouse wheel also
still scrolls while the button is held). A press anywhere else in a row (the status pill, the title) does not tick; the whole box column is
the target, not just the little square. Ticked rows are tinted. As soon as something is ticked a **bar floats at the bottom of the page**
(PC7.10) saying how many are selected, with **Mark as** *Applied / Interview / Offer / Accepted / Unsuccessful* (it lights that box on every ticked job), **Use what the emails say**
(sends them back to the automatic status), **Delete** and **Clear** (unticks all, changing nothing). Pressing one acts on all the ticked jobs
in a single step and unticks them. **Delete asks first**, in the bar itself ("Delete these N jobs from Mimi's list for good? Your folders are
not touched." — **Yes, delete** / **Cancel**): it takes the jobs off Mimi's list **for good** — *Show N hidden* does not bring them back, their
own status choice is forgotten — and **never touches a folder on disk**, so a job's folder is still there afterwards (to hide a job so that
*Show hidden* can bring it back, use *Hide this job* in its ⋯ menu). A question asked about one selection is forgotten if you tick
or untick anything else before answering. Only jobs you can see are ever changed: a status filter that hides a ticked job
leaves it out of the count, and its tick is dropped when you press a button, so nothing out of sight is changed by accident. Ticks are not
kept (they are only for the moment); the statuses and hiding are, in `jobs.json`, exactly as when set one at a time.

**Connect Gmail (a button in the Jobs header, not a tab).** The **Connect Gmail** button in the Jobs page header (PC7.1.1) belongs to Jobs, so it
lives there and not in the top bar. It says whether the mail is connected at a glance — a grey dot and "Connect Gmail", or a green dot and
"Connected · robinson8@gmail.com" ("Connected · 2 mailboxes" with more than one) — and opens the **Connect Gmail** view (PC8) in place of the
table, with **← Back to Jobs** (or any tap in the top bar) to return. At the top of that view a banner says **Connected** (green dot, the
address) or **Not connected** (grey dot, and what to do next); under it come the one-time setup until it is done, one card per mailbox (status,
when it was last read, how many application emails are kept, and **Connect** / **Scan now** / **Disconnect** / **Remove**) and the box that adds
another address. Pressing **Connect** opens your browser on Google's page; you sign in there as that address and press **Allow** — that last
step can only be yours — and Mimi then reads the mail by itself. The key Google gives is kept, so Mimi stays connected between runs (until
Google ends it — see the Testing note below).

**Names, and the same job only once.** A job found only in your email is named by **its job title and nothing else** — never "Reed.co.uk —
Your job application for 'IT Support Engineer'", just *IT Support Engineer* (`logic/JobTitles.kt`). The title is taken out of the subject by
plain patterns for the ways employers word it — a quoted title, "Application for job 289-CS-355-A *Patient Administrator*" (the reference code
is dropped), "Your application for …", "… application at …", "… our role of …", "applied for the … vacancy", "[290-WCCS-2440] …", a title with
boilerplate after it ("- Invite to Video Interview", "– Unfortunately, …") or before it ("First stage interview - …"). When an email names no job
at all ("Application Update", "Thank you for applying") the **employer** is used ("We've sent your application to Brookfield" → *Brookfield*), then the
sender's name, and a person's name ("Walker, Jamie") is never used. Where the emails about a job disagree, the title most of them give wins,
and the more specific one breaks a tie; an email that names nothing at all is labelled "Application from <sender address>" so you can recognise it (and Delete it if it is not a job). **The same job is one row:** emails about it are joined when they name the same title from the same
sender (any sub-domain: `trac.jobs` and `recruit.trac.jobs`), or a title of three or more distinctive words from anyone, or an email that names only an employer ("update on your application from hireful") with another that names the same employer or comes from that employer's own domain — but two generic
titles from different employers ("IT Technician") stay two jobs. **Folders that are the same job are one row too**: a folder with a *short*
name (one or two distinctive words, like "Army") that is entirely inside another folder's name ("IT & Communications Apprentice UK _ Army"),
when no third folder uses those words, is the same job — the row is named by the fuller folder, its line says "Same job: also the folder
"Army"", a status you set on either counts, hiding or deleting the row hides or deletes both, and emails about either land on it. A complete
title of three words or more, or a generic word that several folders share ("technician"), never merges folders. Nothing in your folders is
moved or renamed. All of this is worked out again from what is already kept, so no re-scan is needed when it changes.

**Jobs found only in your email, and emails you delete.** An application Mimi finds in your email that no folder matches is a row of its
own in the same list (its line says "From the email of …"), numbered by when you applied like the rest. **Mass mail is ignored**: newsletters,
notification digests, alumni mailings, job-alert digests and customer-support desks (judged by the sender's name and the first part of its
domain, and the subject) can't create or change a job, whatever words they use — so a networking site's "interview tips" or a university's
"shortlisted for awards" doesn't make a job. **An email you delete from Gmail takes its job with it**: on each scan, any email Mimi read earlier
that Gmail no longer lists (inside the year it searches) is dropped, along with a job only it created, and the scan says "Dropped N you
deleted from Gmail". An empty list, or one cut short at the limit, never deletes anything, and mail older than the search covers is kept.
For something that isn't a job but slipped through, **Delete** it from the list as above.

**The same mailbox in every spelling.** The first mailbox is `robinson8@gmail.com`; the same mailbox is recognised however Google spells it
(`googlemail.com` for `gmail.com`, dots, `+tags`). The chips above the table filter it by status. **Scan all mail** reads every connected mailbox. The rules were written from
typical UK employer and recruiter wording and first tested on invented emails; the first real scan (129 emails) then showed three more shapes to
guard against, now covered — "Congratulations, you've *successfully* applied" is a receipt, not an offer; "shortlisted for awards" is not an
interview; mass mail is ignored — so a real email may still be missed or mis-read, which is what the Why column, the stage boxes and Delete are for.
**Gmail's reading allowance:** Google gives this project 6,000 units a minute per user and each email costs 5, so Mimi reads about ten a second,
waits and retries (20, 40, then 60 seconds, or whatever Google's *Retry-After* says) if Google says it has slowed it down — the progress line
can sit still for up to two minutes meanwhile — and if a pass is still cut short, keeps what it read and tells you.

**Connecting Gmail (once).** Read-only: the app asks Google for the single permission `gmail.readonly`, so it can read mail but not send,
delete or change any. It uses Google's own "installed app" sign-in — the browser opens Google's page, you sign in *there* (Mimi never sees
the password) and agree, and Google hands a one-time code to a tiny listener the app runs on this PC for a minute (127.0.0.1 only, protected
with PKCE and a random state; an answer that isn't the one asked for, or that signs in as a different address, is refused). For that Google
needs a "client file" made in your own Google Cloud project; the page walks through it with buttons that open each Google page: create a
project, turn on the Gmail API, set up the consent screen (External, add your Gmail address as a test user), create an OAuth client of type
**Desktop app** and download its JSON. Leave it in Downloads (the page finds it: **Use this file**) or save it as
`%APPDATA%\a2-desktop\gmail-client.json`. While the app is in Google's "Testing" state Google ends the connection after about a week (press
Connect again; publishing the app on the same consent screen stops that). **Disconnect** forgets the key and tells Google to revoke it; the
jobs already found stay.

**What is kept, and where.** `%APPDATA%\a2-desktop\jobs.json` holds, per mailbox, only the small event each application email boiled down
to — what it means, the date, the sender, the subject, the one sentence that shows why, and a bag of its distinctive words so it can still be
matched to a job added later — plus the ids of messages already read (so a scan only reads new ones) and your own status choices and hidden
jobs. It never holds an email's text, and no key. The long-lasting Google key lives apart, in `gmail-tokens.json` (readable by your Windows
user only, like the phone's pairing key), and the client file in `gmail-client.json`. Mail goes straight from Google to this PC; nothing
else is sent anywhere. A scan reads up to 300 emails a pass (three passes per press; the page says how many older ones are left), looking
back a year. If the rules change in a later version the old reading is dropped and the next scan reads everything again. With no client
file and no connected mailbox the Jobs page never touches the internet.

Tests: `JobTrackerTest` (the rules, matching, folders), `GmailTest` (the whole sign-in and reading, against a fake Google on this PC),
`JobsStoreTest` (scanning in passes, remembering, your choices, no email kept), `JobsPageUiTest` (the page on screen).

## The phone's Calendar page, tightened (2026-11-27)

The phone's Calendar was rearranged to save height and to read like the desktop's. From the top:

1. **A thinner top row.** The row is 40 dp (was 48), the menu / arrow buttons 36 dp, the jelly phone button 36 dp with a 28 dp phone (was 44 / 34) and the 👾 button 30 dp (was 36). The **weekday names** sit tight against the month (no space above or below).
   The date squares keep their size.
2. **The day cells (`DayCellBody.kt`, `HabitNeon.kt`).** The habit **dots are gone**. As on the desktop, a day's habits are **two thin neon lines inside the cell, down its left and right edges**, in the habit's colour (several habits
   share each line equally, top to bottom, at most six; half brightness). The day's **task and event emoji moved to the top right** (where the dots were): one under the other, at most two, a third becomes "+n", shaded while still to do.
   On a narrow cell that also shows shift times only the first emoji is drawn. (**The selected day** is no longer filled in blue and outlined: see "The selected day rises" below.) **Today's frame** follows the desktop's rule: **white when the day has a habit colour, red when it has none** — and since
   2026-11-28 the white one is **a thin line, about 1.8 dp, going round the very edge of the border** with a soft glow (it was a 4.5 dp frame): drawn in plain Compose by `todayWhiteGlow` / `todayWhiteTube` in `ui/theme/HabitNeon.kt`
   (the red frame is still the Android blur drawing in `NeonFrame.kt`). The cell's words start 6.5 dp in, clear of the lines (the habit lines sit 2 dp further in on today's cell); the **emoji sit over the top-right corner**
   instead of taking a column of the row, so a shift time is never clipped by one; shift times are 9.5 sp so `09:00` fits next to a second emoji on a 411 dp phone.
3. **Under the month, one stack with no boxes and no gaps** — the sections are not glass cards any more; **a line of white neon** (`NeonDivider`, the same soft snowy white as the desktop's line between months, half brightness, fading out at
   both ends) cuts between one and the next. In order: **Tasks | Skin care** (one row), **Journal ▾**, **Supplements ▾**, the **Vitality** card, the **Habits** information.
4. **Tasks (left half).** "Tasks" and a "+" (add an event or a task); each row is the emoji, the title with how far off it is under it (red when overdue) and the tick. The **History drop-down, the "Manage Tasks" button and the Calendar
   History button are gone** (the Manage Tasks and Calendar History screens still exist in the app but nothing on the Calendar opens them now).
5. **Skin care (right half).** **One evening at a time**: its day (Today, Yesterday, Tomorrow or "Fri 28 Nov") with a ‹ and a › that walk to the evening before and after, the product it puts on (its code, **NC**, and its name) and a
   **tick** (today and earlier, not on a rest night). **Hold the product's name** to choose another for that evening — a plain press does nothing, so a finger passing over cannot change it; the evenings after it are planned again at
   once (the same planner as before: `setChosen` then `planRoutine`), so the routine stays even. Picking another date on the month shows that evening; the arrows then move from there. The ⚙ opens the same settings window as before.
6. **Journal ▾ (it replaced the pop-up).** Pressing a date no longer opens the little **Log Habit / Add Event** pop-up (retired numbers 0.4 and 0.8 are never reused); it only picks the day. The **Journal** drop-down is the desktop's Journal card:
   **Habits** (press to log on the picked day, again to take it back; the figure under each is what it is worth THAT day) and **Repeating** (every repeating task and event, each title once, soonest first: press to say it is done on that day, or
   today when the day is still to come; a done one is lit and cannot be pressed twice). An event or task is added from the **+** on the Tasks. The daily notification's **+** now opens the Journal on today. Closed by default; kept as left.
7. **Supplements ▾ (compact).** Closed it is one thin row: "💊 Supplements · **3 of 8** · TODAY ▾ ⚙". Open, the tablets are **small chips by time of day, side by side** (MORNING … MIDDAY … EVENING … TRAINING at the left, the chips
   running along and wrapping), each with its points and tick — about 165 dp for eight tablets. The "how the two cards are shown" choice (full size / minimised) in the settings window is gone: there is nothing left to choose.

### Consistency counts: points that grow (2026-11-27)

Doing the same thing again within a week makes it count for more — **and a bad habit costs more**. For something done on a day, count how many times it was done in the **6 days before it** (the day itself is not counted):
**1st ×1 · 2nd ×1.5 · 3rd ×2 · 4th or more ×2.5** of its usual points, rounded away from zero (`vitality/Consistency.kt`, unit-tested in `ConsistencyTest`). So **the gym** climbs +10, +15, +20, +25; **a bad habit** falls −15, −23, −30, −38;
**a good habit** (+10 usual) climbs the same way. **Repeating things** (the water change, the bed cover) earn **+6 on time, then +9, +12, +15 for each on-time tick in a row; late is +3 and starts the run again**. Everything is worked
out from the recorded days (nothing new is stored), so changing a habit's points in the ⚙ changes the whole record at once, and the figure under each Journal habit is exactly what that day will score. A day's score is still
capped at 0–100 (the squares and the rank use it), so extra points matter most on a day that lost some elsewhere.

**Which habits are bad and which are good before you say** (`Vitality.kt`): a habit that **breaks the streak habit's streak** is bad, as before — and so now is one whose **name** starts with drink, alcohol, smok…, vape, junk, takeaway
(whole words only); one whose name starts with gym, workout, exercise, run, walk, swim, yoga, stretch, meditat, read, cycl, hik is **good, +10**; a habit that looks good is never bad. For example, a habit called Takeaway is
bad (−15) and Gym good (+10). It is a first guess only: the ⚙ on the Vitality card sets any habit's points and which are bad. Nothing is
written for it — it is worked out each time — so a habit added later gets the same treatment. These rules are the phone's only: the desktop's own Vitality card still scores a habit once, at its usual points.

### The Vitality card, simple at the front (2026-11-27)

- **A person, not an emoji (`MimiAvatar.kt`).** The companion is drawn with plain Compose paths in a round portrait: a young man with a **swept-up quiff**, short stubble and a medium-brown skin tone, shoulders in a slate shirt. His
  **face follows his mood** (`faceFor(band)`): a big grin with squinting eyes when radiant, a smile, a straight face, tired half-lidded eyes, a frown with a bead of sweat when drained, X eyes when out cold, closed eyes and sleeping Zs when
  asleep (nothing recorded yet); he **blinks** every four seconds while awake. The glow, the ring, the sparkles, the cheer and the droop round him are the same as before. (A photo or a face scan to make him look like you is for later.)
- **The front shows only what matters:** the portrait, the big score of the last 7 days with its mood word ("80% Strong") and whether that is better or worse than the week before, the **rank with a bar to the next one** ("🥈 Silver · 34 points —
  26 points to 🥇 Gold"), the **run of blue days** ("🔥 3 blue days in a row"), what he says, today's line ("Today: 4 of 6 taken · 2 to go"), the one thing that would help most, a line of what the week added and took
  ("This week: +45 earned on top · −38 from bad habits"), the first three things that are needed and the last fortnight's squares. The four-box tally, the "skipped" line and the colour-points sentence are gone.
- **"More ▾" opens the rest** (the pill replaced the little arrow, and says what it will do: **Open** from one row, **More ▾** from the front, **Less ▴** from the full card): everything that is needed, the bonus things, the whole 60 days with what each day
  was made of and the colour key, where you are low and the notes on each supplement. The card **opens as the front** unless a size was chosen in the ⚙ (it used to open as everything).
- **The ? window was rewritten in plain words** — "Do good things and your score goes up. Do bad ones and it comes down. The more often you repeat something, the more it counts." — in five short parts: every day is worth 100, on top and off,
  repeat it and it grows (with the real figures), forgiveness, and your colour and rank.

## The selected day rises, with a white light under it (2026-11-28)

> **Reworked on 2026-11-29 — see "The selected day: quicker, smaller and lit from inside" below.** The numbers in this section (lift 4 dp, growth 7%, one second, the light OUTSIDE the box) are history: it is now a quarter of a second, the box reaches out about 2 dp, and the light is inside.

On the month grid, **the day you press is no longer filled in blue** (it was the accent colour at 30% with a lilac border on the PC, and a lilac fill with a white outline on the phone). Now it **rises**: its box lifts **4 dp** off the page and
grows 7%, and **a soft white neon light comes up round it** — a faint halo all round the box and, brightest, **a wide oval of light under it** — so it looks as if the box is floating on its own light. It is **not today's look**: today is a thin
white LINE going round the very edge of the border; this is a glow with **no line at all**, drawn only OUTSIDE the box (the box itself is a plain dark card with a faint white fill, 7%). **Calmed down on 2026-11-28** ("the white light brightness down,
slightly a bit less; a bit bigger; the animation much slower, not too intrusive to the eye"): the light is about **two thirds as bright** as the first version (`SELECT_LIGHT_ALPHA` 0.55 → 0.36, every halo stroke about 0.65 of its strength), a little wider, the box a little
bigger (lift 3 → 4 dp, growth 5% → 7%) and the rise **much slower**.

- **The movement.** When you press a day the light **starts low, under the box, small and dim, and rises** — it moves up to just inside the box's bottom edge, widens (0.35 → 0.88 of the cell's width, 0.22 → 0.66 of its height) and brightens — while the box lifts, over
  **1 second** (`SELECT_MS`; it was 420 ms) with an even, gentle S-shaped easing (slow start, slow end: `SELECT_EASING`). Press another day and the first one **goes back down** the same way (the light sinks and fades, the box lowers) while the new one rises. A day that is already selected when the grid appears (today, when the app opens)
  simply is risen, with no animation.
- **Today and the selected day together.** Today keeps its frame (thin white line with habit colours, red without) — when it is also the selected day it is risen and lit as well. The habit lines inside a cell are no longer moved in for the selected
  day (it has no border now); on today's white frame they still sit 2 dp in.
- **One file on both apps:** `SelectedDay.kt` (desktop: `ui/`; phone: `ui/theme/`), identical but for the package line — `SelectedDayParityTest` fails if the two ever differ (and draws the phone's copy at a phone cell's size). It is plain Compose drawing (no
  blur): a `selectedDay(selected, corner)` modifier that sets a `zIndex`, a `graphicsLayer` (the lift and the growth) and a `drawBehind` (the light), put FIRST on the cell so everything on it rises with it. The halo is ten faint white strokes on the cell's edge
  (`SELECT_HALO_LAYERS`, widths as fractions of the cell's shorter side, so a small phone cell gets a small glow and a big desktop one a big glow); the oval is a radial gradient squashed by a transform; both are drawn with the cell's own shape cut out
  (`ClipOp.Difference`). The pure numbers (`glowCentreFraction`, `glowReachFraction`, `glowDepthFraction`, `SELECT_LIFT_DP`, `SELECT_SCALE`, `SELECT_MS`, `SELECT_LIGHT_ALPHA`) are the ones to change to make it stronger, bigger or slower.
- **The week with the selected day is drawn above the others** (`zIndex` on its row, in the PC's scrolling list and in the phone's grid), so the light under the box is never covered by the row beneath.
- **Tests.** The PC's test build switches the whole effect off (`a2desktop.select=off` in `build.gradle.kts`, like the stars and the pulse) so the other pictures hold still; `SelectedDayUiTest` turns it on and checks, in a real headless window, that the selected
  cell is not blue, has a white light under it that the cell beside it has not, is higher than it was, that the light comes up over time and goes down again when another day is pressed, and that with the switch off nothing happens. Phone: `SelectedDayTest`
  (the numbers, and that the cell no longer asks for the accent colour). Pictures: `build/test-shots/selected_day_risen.png`, `selected_day_second.png`, `selected_day_whole_window.png`, `phone_selected_day.png`.

## The selected day: quicker, smaller and lit from inside (2026-11-29, both apps)

What was asked: "when I click on different dates it pops up and gets enlarged — let's speed it up to a normal speed; don't make it so large that it overlaps the other boxes or the white line between the months, just large enough that I notice it; and let's not have the
light come outwards, have it come inwards". Done in the one shared file `SelectedDay.kt` (so on the phone too; the interop test still fails if the two copies differ):

- **Speed:** the rise now takes **260 ms** (`SELECT_MS`; it was 1000 ms) with the usual quick-start, soft-landing curve (`SELECT_EASING` 0.4, 0, 0.2, 1) — a normal speed.
- **Size:** the box reaches out **only a third of the space between two cells** (`SELECT_REACH_OF_GAP` 0.34): **about 2 dp on the desktop** (cells 6 dp apart), **about 1 dp on the phone** (3 dp apart; you pass the gap to `selectedDay(..., gap = …)`). Of that reach 40% is **lift** (the box moves up ~0.8 dp) and the rest is
  **growth** on all four sides (~1.2 dp each), so the top reaches out the whole 2 dp, the sides 1.2 dp and the bottom hardly at all. The growth is the same few dp on every cell, not a percentage (so a big cell does not reach further than the gap allows). It used to lift 4 dp and grow 7%, which covered the next cell
  and the white line that runs down the middle of the space between the cells (3 dp from the box). It still rises above the others (`zIndex`), and the week with the selected day is still drawn above the rest.
- **Light:** **nothing is lit outside the box any more.** The light is drawn inside the cell's own shape (`clipPath`) in two parts: faint white strokes on the cell's edge that fade **inwards** towards the middle (`SELECT_GLOW_LAYERS`, the old ten strokes), which come further in as the box rises
  (`glowInwardFraction`: half way in at the start, all the way at the end), and, stronger, **a band of white rising from the bottom edge up inside the box** (`SELECT_LIGHT_ALPHA` 0.2; `glowRiseFraction`: from 14% of the box's height up to 56%) — "the neon at the bottom, then rising", now inside. The box keeps its
  faint white fill (`SELECT_FILL_ALPHA` 7%), no line (today's frame is the line).
- **Tests:** `SelectedDayUiTest` (the box's four edges are found in the picture: top 1–3.5 px higher, sides ≤ 3 px, bottom ≤ 2 px; nothing lit in the gaps above, beside and under it; light inside the bottom edge, white and not blue; quick; goes down when another day is pressed; off switch),
  `SelectedDayParityTest` (the phone's copy drawn at 53 x 46 dp: light inside, none outside, top within its ~1 dp reach), the phone's `SelectedDayTest` (the numbers). Pictures: `selected_day_risen.png`, `selected_day_before.png`, `phone_selected_day.png`.

**The Skin care card follows the selected day (PC, 2026-11-29)** — "I know it works for supplements where it changes the supplements date; I wanted it for the skin care too": it used to sit round today and only mark the selected day (with a row of its own at the top for an older one). Now `skinWindowRows` is
round the selected day: minimised **the night before, its own and the night after**; opened **two before, its own, two after**. With today selected (as the app opens) that is exactly what it showed before. The card's top shows the day like the Supplements card's does (**TODAY**, or "Fri 27 Nov"; PC1.5.16),
the selected row is picked out in the middle, the rows before it are small and faint (it was "the nights already gone"), and the plan is worked out far enough ahead to reach two nights past any day you press (up to the month grid's own 3-year plan). Ticking is as it was: an evening that has happened can be ticked late
(or taken back) whichever day the card is on, one still to come has no tick. A day before the routine began has no evenings: the card says "No skin-care plan for this day" (PC1.5.17). Reference numbers: tonight's tick 1.5.5, last night's 1.5.6, the night before 1.5.6.2 (wherever those are among the rows), the selected older day 1.5.6.1, any other older row 1.5.6.1.n. The
**phone's** Skin care half already followed the day you pressed (and has its own ◀ ▶ day arrows), so nothing changed there.

## The phone's month grid scrolls smoothly (2026-11-28)

Until now the phone's month grid **jumped a whole month for every swipe** up or down (the month slid away and the next one slid in), so the end of one month and the start of the next were never on show together. It now scrolls **the way
the desktop's grid has since 2026-11-21** (see "The scrolling month grid"): one long list of week rows, Monday to Sunday, from five years back to five years ahead (`ui/calendar/MonthScroll.kt`, `ScrollingWeeks`).

- **A finger moves the weeks by exactly the distance it travels** — a little at a time, with an ordinary flick that carries on and stops by itself — and it never jumps to the next month. Stop anywhere: **the end of one month and the start of the
  next are on show together**, and you can scroll back and forth between them as often as you like.
- **The month name above the grid follows the scroll.** It is the month most of the six rows in view belong to (the month of the Thursday of the third row), so it changes about three weeks into the next month, going on or back. Tap the name: the Month Overview,
  as before. The dates behind the grid (the first row, the row of a date, the month shown, where a month begins in a week) are the desktop's own, and a test compares the two.
- **A line of white neon where a month begins** — the same soft snowy white as the lines between the sections of the page (`NeonLineWhite`, half brightness) — drawn as a staircase along the cell edges: under the last days of the old month, down the edge
  before the 1st, along the top of the new month's days (or straight across the top of the row when the 1st is a Monday). It is cut off at the grid's edges, so a month that begins in a row half scrolled away never lights the weekday names above or the sections below.
  **Every day is a real day of its own month** with its habits, work times and emoji: the first and last weeks of a month no longer have blank squares.
- **Six rows tall, always** (294 dp: six rows of 49): a month needs four to six rows, and a grid that changed height as it scrolled would shove everything under it about. So the sections under the grid stay put as the months go by — and a five-row month now
  takes 49 dp more than it did, a four-row one 98 dp more.
- **The ‹ › arrows, Today, and the other things that name a month scroll the grid to that month's first week at the top** (how a month always looked at rest): a month or so slides smoothly, a long way (Today from years off) goes at once, and while it slides the name does not flick through
  the months in between. **Today** also takes the page back to the top and flashes today's cell once the grid has got there. A date picked on the Vitality card and the daily notification's **+** scroll to that month too. A finger that takes the grid over on the way stops the slide,
  and the name is then the month really in view.
- **One small trade-off:** the list cuts everything at the grid's top and bottom edge, so the selected day's lift and its light are trimmed when that day is in the very first or last row on show (the lift loses its top 4 dp, and the light under a box
  in the last row stops just below it) — as on the desktop's grid. In every other row it shows in full. (Making room for it would show a sliver of the neighbouring week at rest.)
- **A finger on the grid scrolls the grid; a finger anywhere else on the page scrolls the page** (a vertical drag on the grid has never moved the page). Coming back to the Calendar from the Month Overview, the grid rests on the month that was in view — it does not repeat an arrow pressed long ago.
- **Behind the scenes:** the habits and emoji are worked out for the days of two months either side of the month in view (`gridDataRange`, so the weeks on show always have them, even with a flick running ahead of the name) and the emoji (`emojisInRange`) off the main
  thread, so a scroll never waits for them. `MonthSwipe.kt` and the sliding animation are gone. The menu opens only with its ☰.

Tests: `MonthScrollTest` (the phone's dates, the rows, the six-row height, `gridDataRange` covering every position the grid can be in), `DayEmojisTest` (`emojisInRange`), `PhoneMonthScrollTest` (the phone's real `ScrollingWeeks` driven with finger events inside a page that scrolls:
the distance moved, the name, a flick, the arrows, a slide through a month, a finger taking over, coming back, a tap on a day, page against grid, the neon line and where it is cut off, the selected day's pictures in the top, middle and bottom rows, and a comparison with the desktop's dates); 18 deliberate breaks of the code were all caught.
Seen only in the headless pictures (`build/test-shots/phone_month_scroll_*.png`) — not yet on the real phone.

## The 👾 moves to the Habits card (2026-11-29)

**Where it is.** The 👾 is no longer a button in the top bar (**PC0.5 is retired**, never reused). It is a small **chip at the right of the Habits card's title** (**PC1.6.1**): the emoji with **the time left in small type beside it** — `42h 30m`, `42m`
when it is under an hour, `now`, or `passed` for a picked moment that has gone by. Pressing it shows and hides the countdown card (PC1.14) above; while the card is showing the chip is lit in the countdown's green. The countdown card's own headline is smaller
too (20 sp, it was 30; "I don't need it to be that big in the text").

**The 👾 flies to the day.** While the card is showing, the day it counts to has **the 👾 in the middle of its cell** (**PC1.2.2**) and a **green neon ring** round the cell that slowly breathes. When you open the card — or the day changes — **the 👾 takes off from its chip on the Habits card
and flies across to the day** (**PC1.2.3** while it is in the air: an arc, with a soft green glow, a little bigger half way, about 0.85 seconds), then pops into the cell and stays, so the eye is taken straight to it. The cell's own 👾 waits until it has landed, so there is only ever one.
On **Automatic** it is the first day of your next days off; with **Pick your own date** it is the day you press — it flies there again, and the time left on top changes at once. When the target changes because of the card (Automatic, the card being opened) the month grid **scrolls to it**, so you can always see where it is; a day you press on the grid yourself needs no scrolling, and when Mimi starts with the
card already showing the grid stays on the month it opened on (the 👾 is there if its day is in view). Today keeps its own frame, so the 👾 alone marks it.

**Hover to preview.** While **Pick your own date** has the calendar armed, holding the pointer over any day shows **the time left to that day** — on the chip and on the card, a little dimmer — and when the pointer leaves, it goes back to the real target.
(It only does this while the calendar is armed, so ordinary browsing of the grid never changes the countdown.)

**The time is a small button (PC1.14.16)**, `🕒 08:30`, **at the right of Pick your own date**, on the same row — so the card no longer grows when you pick a date. Press it and the time box (PC1.14.10) and its **123** key (PC1.14.11, the number pad) drop down under the buttons; press it
again and they go away. Arming the calendar or pressing Automatic does not touch it. Once the box is down, pressing a day on the calendar hands it the keyboard, so you can type `1730` at once. **The hint line (PC1.14.14, "Press a day on the calendar") is gone** — the Pick button itself says
"📅 Press a day…" while the calendar is armed. Retired numbers: **PC0.5, PC1.14.14**.

**On the phone** the same idea: the 👾 chip sits at the right of the **Habits** section's title (**0.3.4**; the Calendar's top-row 👾, 0.1.8, is retired) with the time left beside it, and pressing it drops the countdown section down as before (the headline is 18 sp now). The day it counts
to has **the 👾 in its corner and a green ring** on the month grid, the grid scrolls there when it changes, and **the 👾 flies there from the chip** (0.1.11 while in the air) exactly as on the desktop — it is the very same file (`DayOffFlight.kt`) in both apps, and a test checks that. Not on the phone: hovering (there is no pointer) and the time as a small button (the time box is still inside the date picker). **The phone build with this (and with the Morning shot, the 03:00 care day, the rest nights and the new title) is built — `app-debug.apk` — but is not installed on the phone yet**: it was not connected to the PC by USB, so there was nothing for `adb install` to reach.
Until it is installed, the phone still shows the old Calendar (👾 button in the top row, "Creatine", the old title); the PC and the old phone still sync, because the supplements keep their old internal names.

## The month wheel (2026-11-29, desktop)

Scroll the month grid with the mouse wheel — or let the ‹ › arrows or Today slide it — and **a card slides in between the Supplements and the Skin care** (**PC1.18**) that names the months going past: five rows, **the month in the middle fully bright**, the ones either side of it
at about 80% and fading away beyond that, so you can see which month you are in and what is coming. The other cards are pushed down with an animation. **The Supplements card folds itself down** when it comes up, to keep the column's room, and **stays folded** afterwards
(open it with its arrow again if you want it). **Five seconds after the scrolling stops the wheel slides away**. If the cards are set to **"full size always"** (⚙ → how the cards show) the Supplements have no arrow and stay open — the wheel still comes up, between them and the Skin care.

## The care day starts at 03:00, not midnight (2026-11-29, both apps)

The Supplements card, the Skin care card, the Kindle page and "Ask Mimi" all work on the **care day**: the date of the moment three hours ago. So at 00:30 they are still on **yesterday evening** (you have not gone to bed yet), and at 03:00 they move on to the new day. The day
selected moves on by itself at 03:00 **if it was the care day** — a day you picked by hand stays. The **Today** button takes the cards to the care day. The calendar's own **today** (the red/white frame, the month grid, the title) still changes at midnight. (This is meant to cure the
evening supplements and skin care that showed blank after a late night: the likeliest cause was Mimi restarting after midnight and opening on the new date, with nothing ticked on it yet. I could not prove that from the data — no ticks were stored for 27 or 28 November.)

## Morning shot, Clove and Garlic (2026-11-29, both apps — Clove and Garlic synced the same evening)

**Creatine is now the Morning shot** — one row with one tick in the Morning group — and it says what it is a mixture of on a second line: **"Mix: creatine, apple cider vinegar, turmeric, cayenne powder"**. The cayenne powder no longer has an evening row of its own (it is in the shot;
the one-off tidy removes the row and its ticks the first time the new Mimi starts). On the desktop the old **Chewed clove** is now just **Clove** and **Chopped garlic** just **Garlic** (their ticks stay). The Morning shot, with its mix line, **is on the phone** (shared code). Points and notes follow the new name ("Morning shot" is worth the creatine's old 3).

**Clove and Garlic are on the phone too (2026-11-29, "sync the clove and garlic to the phone too").** They stopped being "added by hand" entries that only this PC knew and became **real supplements both apps keep** (`Supplement.CLOVE`, `Supplement.GARLIC` in the shared
`Supplements.kt`), each an every-evening tick in the Evening group on both cards, counted for nothing in the safety check, with the "!" popup on the PC. They are on the card **only from the day they were begun** — the day each was added here —
and not before, so the days before have nothing on them (this is `VitaminSettings.began`, kept in the care record on the phone; the "vit.begin" command sets it, the phone answers with its record). **The hand-over happens by itself** the first time a phone that has this version is
connected: the PC begins each in the record, ticks across every day you had ticked it, moves its "!" note, and only then takes the hand-added entry away (`data/PromoteSupplements.kt`; every step sets rather than flips, so a half-finished hand-over just carries on). Until then — an older phone app throws away a
supplement it doesn't know — the hand-added Clove and Garlic stay exactly as they were; the phone announces the new ability with the feature name `supplements.begun`. They are no longer put in on a first run or offered by the "+" button.
**Clove water, Ashwagandha and Wellman are still desktop-only** (say so if you want them synced too). The phone's Ask Mimi understands "I took my clove" and "garlic done" (but "clove water" is not the clove).

## Skin care: the day before, the date, and rest nights (2026-11-29, both apps)

- **The date beside Today.** The row for the care day says `Today 28 Nov` (a fixed-width date column), and each evening has a small line under its name saying **what you used the day before** — `Day before: Niacinamide` — or, on a rest night, `Rest day · day before: …`. If the day before was skipped it just says `rest`.
- **A past evening you never ticked is a rest night.** It never says "missed": it reads as a quiet **rest** (the planner already worked it that way — an unticked evening counts as not done and the next evenings are planned round it). The tick is still there, so ticking it late brings the product back and
  re-plans. Both apps work it out from the same shared planner, so they always agree about which evenings were rest nights; nothing is written to your data to do it.

## The Calendar's title (2026-11-29)

Desktop: **`SUN 29 November 2026`** (the first three letters of the day, the date with no "th", the month in full and the year) while the month in view is the current one, `December (12) 2026` for another. Phone: **`SU 29 NOV`** then the month's number **11** (accent colour) and the year's last two digits **26**; another month says
`DECEMBER 2026` and its number.

## The habit lines have a hot core (2026-11-29, both apps)

The neon lines in a day's cell now have a thin **whiter, hotter core** down the middle of each coloured line (0.8 dp, 60% towards white), like a lit tube.

## Reference-mode numbers changed (2026-11-29)

New: **PC1.8.1.11 / PC1.8.1.12** (the Clove and Garlic ticks; with their "!" 1.8.7.n, points 1.8.14.n and strip names 1.8.13.n for n = 11, 12), **PC1.6.1** (the 👾 chip), **PC1.2.2** (the 👾 on the grid), **PC1.2.3** (the 👾 in the air, only while it flies), **PC1.14.16** (the time button), **PC1.18** (the month wheel), **PC1.5.15.n** (the skin care note line), phone **0.3.4** (chip), **0.1.11** (the 👾 in the air) and **0.23.10** (skin note). Retired and never to be reused: **PC0.5** (top-bar 👾), **PC1.14.14** (the hint line), phone **0.1.8** (the top-row 👾).

## Day off countdown (the 👾 chip on Habits and the card above it)

**2026-11-29: the 👾 is no longer a button in the top bar (PC0.5 is retired).** It is a small **chip on the Habits card** (PC1.6.1) — see "The 👾 moves to the Habits card" above for the chip, the 👾 that lands on the day, the hover preview and the small time button.
Everything below still describes the card itself, except where it mentions the top-bar button, the hint line (gone) and the time box dropping down by itself (it now comes with its own button).

The old top-bar **👾** button was **just the emoji**, like the phone's — lit
while the card was showing (until 2026-11-19 it also showed the hours and minutes under the emoji, e.g. `42h 30m`; that is gone, the card says it).
The **👾 card** sits at the very top of the Calendar's right-hand column, **above the Upcoming card** (PC1.16) and the others (PC1.14). Since 2026-11-20 it is just **the time left**
in words (**42 hours 30 minutes**, "until Friday 13 November at 08:30") and **two buttons** under it: **👾 Automatic** and **📅 Pick your own date**. The
button that matches how it is counting is lit in green (Automatic until you pick a date). **Pick your own date** (changed 2026-11-26) **no longer drops a calendar down**:
it **arms the main calendar** — the page's subtitle says "Press the day for your countdown" and the card shows "← Press a day on the calendar" — so you scroll the month grid as you always do and
**press the day**; that day is the date (at the time already set, today or later; a day that has gone is only looked at), the **hours and minutes on top change at once**, and **only the time drops down**
in the card. **The calendar stays armed** (changed 2026-11-27 — before, it disarmed after one day and every new date meant pressing Pick your own date again): the hint now says "← Press another day to change it", and
**every day you press is the new date, instantly**, until you press **Pick your own date** again (it stops picking but **keeps the date**), press **Automatic** or close the card. (Everything below the card moves down with it.)
**Automatic** goes back to counting to your next days off and puts the drop-down away; closing the card puts the arming away too.
The card is showing when Mimi starts; the ✕ in its corner, or the 👾 button, hides it, and the button shows it again (from another page the button takes
you to the Calendar with the card showing).
(Until 2026-11-18 this was a little panel sliding up from the bottom-right corner, with a time box and a "Pick my own date and time" pop-up; until
2026-11-19, four neon wheels — date, month, hour, minute — stood where the calendar is now; until 2026-11-20 it had a title, a month calendar, "Choose the
day" / "Choose the time" headings and hour and minute wheels. All of those are gone.)

- **Nothing to set up:** which days are off comes from the work times your phone shares (the same ones the Calendar shows as OFF), so
  the card follows your rota as it changes. It counts to the **first day of your next run of days off** — the first day off after a
  day's work (the same idea as "On my first day off" in Smart days). If you are already on a day off, it says so and counts to the next
  run rather than to tomorrow. A day the phone never read is not a day off.
- **No day off to count to → Sunday:** if the phone hasn't sent any work times yet, or none of the days they cover starts a run of days off,
  it counts to the **next Sunday** at the same time instead — and says so under the countdown ("No day off found in the work times Mimi has,
  so this counts to Sunday.").
- **The calendar is the main one** (it was the card's own drop-down of three rows of weeks, PC1.14.7, until 2026-11-26 — that number is retired). **Press Pick your own date**, then **scroll the month grid** (the mouse wheel,
  the arrows, Today — nothing changes about it) and **press a day**: it keeps all its work times, emoji and habit neon, and the day you press is also the one the page shows.
- **The time box (PC1.14.10)** — **floating** (changed 2026-11-26; **2026-11-27: the green neon halo and tube round it are gone** — just a hairline edge — **and the digits are half the size**, 17 sp instead of 34, in a smaller box): a dark rounded panel with a small **TIME** over clock-style digits. It drops
  down when you press Pick your own date, and **after you press a day on the calendar it already has the keyboard**, so just type **0830** or **830** and the colon goes in by itself ("8:30"). A **whole time is used the moment its last digit goes
  in**; a short one ("17") is used when you press **Enter** or leave the box (17 = 17:00). Typing over a time that is already there starts a new one. A
  time that isn't a time of day (12:75) turns the box and its digits **red** and is not used. The time is the one it counts to on your days off (08:30 until you change it) **and**
  on the picked date: both buttons share it. The controls have no animation.
- **The number pad (PC1.14.12)** — a **round key with a grid of nine dots on it** (PC1.14.11; it was a "123 ▾" pill) beside the time box drops a floating panel of **round keys** down under it, like a cash machine or a calculator:
  **7 8 9 / 4 5 6 / 1 2 3 / ← 0 ✓**. Press the digits to type the time (the same rules as the keyboard: a whole time is used at once, the next digit
  after a whole time starts a new one), **←** takes the last digit off, **✓** (green) uses a short time like 17. The dot key puts it away again; it glows green while the pad is down. Numbers and signs only, no words. (If you meant the
  other layout — 1 2 3 on top, like a phone — it is one line, `KEYPAD_DIGIT_ROWS` in `logic/ClockEntry.kt`.)
- **What it does:** pressing a day on the armed calendar **picks that date** (at the time in the box). A picked moment that has gone by says "That time has passed". **Automatic**
  forgets the picked date (the time of day stays) and puts the drop-down away. What you choose is kept in `day-off-timer.json` in `%APPDATA%\a2-desktop`.
  The **phone's 👾 drop-down is unchanged** (its own month calendar with arrows and the same kind of time box); its day cells are the very same code
  (`ui/DayOffCalendar.kt`).
- **Rounding:** the minutes are rounded up (4 h 19 min 58 s reads "4 hours 20 minutes"), so it reaches "Now" only when the moment
  arrives, and it allows for the clocks going forward and back.
- Reference numbers: PC0.5 the button; PC1.14 the card — PC1.14.1 the time left, PC1.14.8 Automatic, PC1.14.9 Pick your own date, PC1.14.14 the "Press a day" hint,
  PC1.14.10 the time box, PC1.14.11 the round pad key, PC1.14.12 the number pad with PC1.14.12.n its keys (n = the digit, 10 = ←, 11 = ✓), PC1.14.13 the
  ✕. Retired, never reused: the old PC0.6 and its sub-numbers, PC1.14.2 (date wheel), PC1.14.3 (month wheel), PC1.14.4 (hour wheel), PC1.14.5 (minute
  wheel), PC1.14.6 (Use automatic) and PC1.14.7 (the card's own calendar).

This is the automatic version of the separate "Time Until" desktop app (`Desktop\TimeUntil`, which counts down to any time you say or
type). That app isn't part of Mimi and was left as it was; the card has no voice input.

The calendar's day cell is a file shared with the phone (`ui/DayOffCalendar.kt`; `NeonWheelParityTest` fails if the two copies ever differ). The neon wheels
(`ui/NeonWheelPicker.kt`, also shared) are no longer used by either app — `NeonTimePicker` and `NeonDayOffPicker` are still in the file, unused.
The week list is desktop-only (`ui/DayOffWeekList.kt`), the time box and pad too (`ui/DayOffTimeEntry.kt`), and the typing rules are in
`logic/ClockEntry.kt`.
Tests: `DayOffCountdownTest` (which moment, Sunday, a picked date, the automatic day, rounding, the clock change, the saved setting including the
pick), `ClockEntryTest` (the colon going in, whole and short times, the pad's digits and back), `DayOffWeekListTest` (where the list starts, the month line),
`NeonWheelTest` (the wheels, still tested) and `DayOffCardUiTest` (the button is just the emoji and never changes, the card above Habits,
showing/hiding, the two buttons and which is lit, the drop-down, three rows scrolling by mouse wheel for three years, tapping a day picks it, past days
don't, the 👾 staying on the next days off, the work times in the calendar, Tab into the time box and typing, Enter, the keypad and its layout, Automatic,
what is kept, following the clock).

## The Vitality card (2026-11-25)

A card in the **Calendar's right-hand column** (PC1.15, under the Upcoming card, above Habits — and under the 👾 card when that is open): a **companion emoji** whose mood shows how well
the last week's vitamins have gone, and a **60-day record** of what was taken and what was missed. It is a personal motivator with Mimi's own scoring, **not a medical
measure**. Desktop only (nothing goes to the phone).

- **How a day scores (0–100) — the points (2026-11-25, second version):** **every day is worth 100 points, shared out between what was on it.** The shares are
  **💊 vitamins & supplements 50** (the share of that day's doses taken — the built-in tablets and what you added with +), **🧴 skin care 30** (only an evening with products on; a rest night
  has nothing to confirm; done when you tick it, and only from the day confirming began) and **🔁 recurring things 20** (the bed sheets, the water change, the haircut… — see below).
  Whatever was **not** on a day gives its share to the rest, so a day with only vitamins is still worth the full 100. Then **minus 15 for each bad habit**, **plus 10 for a gym day** and **plus 10 for each bonus thing done** (never above 100).
  - **Recurring things** count on the day each is **done** — **on time (done on or before the day it was due) earns all of its share, late earns half, and one that went overdue with nothing ticked
    earns none**, charged on the day after its due day (once, not every day). The tick history is kept from 2026-11-25 on this PC (`calendar-emojis.json`); earlier ticks count as on time.
    Only recurring things count (one-offs don't).
  - **The allowance — life happens:** **each thing** (each vitamin, the skin care, each recurring thing) **can be missed 2 times in any 60 days (two months) and it costs nothing** — it counts as done
    and the day says **"Excused: Zinc (free miss 1 of 2)"**. The third miss in the window costs points. (The first misses in the 60 days are the ones forgiven.)
  - **The ? button (PC1.15.8)** opens **"How points work" (PC1.15.9)**: all of this, with the numbers read from the same constants the card scores with.
  - A day with nothing ticked and nothing on record (before ticking began, or still to come) has **no score** and is drawn as an empty outline rather than a failure. **Today** is scored by what has
    been done *or can still be done*, so it doesn't start the morning at zero: a dose or the evening's skin care only counts against today once the day is over / it is marked not done.
- **Where I'm low (PC1.15.15, 2026-11-26):** at the end of the card, **each section that has been running low over the last 30 days, with the numbers and how being low on it could be affecting you** — a red title per
  section, then each item under it with a grey **↳** line saying what it is for / what missing it can do:
  - **💊 Vitamins & supplements, one by one** — any dose **taken on fewer than 70% of its days** (once at least 4 days were counted), worst first, e.g. "Zinc — taken 9 of 30 days (30%)  ↳ Helps your immune system,
    wound and skin healing… low intake can mean more colds and slower healing". Every built-in supplement and the ones you added (Wellman, ashwagandha, vitamin C, clove…) has its own words; anything else points to the **!**.
  - **🧴 Skin care** (under 70% of evenings done), **🔁 Upkeep** (the recurring things that are overdue now — water change, bed cover, haircut each say what neglecting it does), **🏋 Gym** (no gym day in the last 7)
    and **💥 Bad habits** (logged twice or more in 30 days; smoking, alcohol and takeaways each have their own line, any other says it costs 15 points a day).
  - **The gym and the habits come from the phone**: when the phone's last data is more than a day old they can't be judged, and the section says so ("…whose last data is 8 days old") instead of guessing.
  - It is **general information, not medical advice — a missed dose is not a diagnosis** (said at the bottom). The tablets are counted as missed even when the allowance forgave them for the points: this list is about
    your body, not the score. "✅ Nothing is running low" when nothing is. Code: `logic/LowSpots.kt`, tests `LowSpotsTest`.
- **What's needed (PC1.15.12, 2026-11-25):** under the companion, a short list of what to do **now** to earn the day's points, most pressing first: **the recurring things that are overdue**
  (in red, the longest overdue first — "🔁 10% Water Change — 44 days overdue"), **the vitamins still to take today** ("💊 3 to take today: Zinc, K2, Omega-3 +1 more"), **tonight's skin care**,
  the recurring things due today or coming up, and last, in gold, **the bonus things on offer**. It says "✅ Nothing needed right now" when there is nothing.
- **Bonus things (PC1.15.13, 2026-11-25):** things that are **never required and never missed** but **add +10 to a day they are done** (so they can make up for a miss; the score still tops out at 100) —
  a **massage** (meant to come round every 2 months) and the **sauna** (no schedule: any day; the first one is marked done on 20 Nov 2026). **A button for each sits under "What's needed"; press it to
  tick it on the day selected on the Calendar** (today if that day is still to come), press again to take it back — **its emoji then shows in that day's cell, in full colour, like a done event**, and the day
  detail says "⭐ 🧖 Sauna · bonus +10". Point at a button for when it was last done and when it is next due. A scheduled one is only listed under "What's needed" once it is within 2 weeks of its date (or due);
  one with no schedule is listed every day until you have done it that day. **The ✎ button (PC1.15.13.99) opens "Bonus things" (PC1.15.14):** **− / +** change how many months between (down to "any day"),
  **✕** takes one away, and the **Add one** row adds your own with an emoji. A massage with nothing done counts its 2 months from the day it was put in (25 Nov 2026) — set the real date by pressing its
  button on the day it was last done. Kept on this PC in `vitality.json`.
- **The rank (60 days):** every square is worth points by its colour — **blue +3, softer blue +1, violet −1, red −3**, no record 0 — and they add up. **🌱 Rookie → 🥉 Bronze 10 → 🥈 Silver 30 →
  🥇 Gold 60 → 💎 Diamond 90 → 👑 Legend 120.** The rank line (PC1.15.10) under "last 7 days" says e.g. **"🥉 Bronze · 20 pts · 10 to Silver"**, and a line under the squares (PC1.15.11) shows the tally —
  **"12 blue +36 · 10 soft blue +10 · 8 violet −8 · 6 red −18 = +20 pts"** — and the key shows each colour's points. A lot of reds and violets takes the rank below zero.
- **The companion** is the average of the last 7 days' scores (today included) and changes face and glow: 😁 Radiant (90+), 🙂 Strong (75+), 😐 Steady (55+), 😕 Run down (35+),
  🥴 Drained (15+), 😵 Out cold; 😴 asleep until there is a record. It **breathes and bobs** (a healthy one with a blue glow and orbiting sparkles, a tired one barely moving, a drained
  one shivering). It says a short line about how it feels, and when it is running low it names the dose you keep missing.
- **The ring** round it fills clockwise as today's doses are ticked. **Bad habits crack it**: a red crack for each one logged in the last 7 days (up to three) and a throbbing red edge.
  **A gym day charges it**: a gold ⚡ bolt that pulses, "Power-up! Gym today (+10)", and "⚡ N gym days this week" otherwise. The gym days come from the workouts on the phone.
- **Which habits are bad:** by default the ones that **break your streak habit's streak** (the phone's own link). The **⚙** button (PC1.15.4) opens a window with a switch for every habit
  (except the streak habit itself) to choose your own list; **Use the default** goes back. Kept on this PC in `vitality.json`.
- **The 60-day record:** one square a day, oldest top left to today bottom right, three rows of twenty. **Bright blue = a blue day (90+)**, softer blue 70+, violet 40+, red under 40,
  an outline for no record. A small **gold dot** marks a gym day and a **red dot** a day with a bad habit. Today has a soft white ring and the day selected on the Calendar a bright one.
  **Point at a square** to read that day (score, then a line for the vitamins, the skin care and each recurring thing with the points it gave — "+41 of 62" — what was missed or excused, the bad habits, the power-up) and **press it** to show that day on the Calendar.
  Under it: **"N blue days"** and a thin bar towards 60 — **the goal is as many blue days as you can in the 60** — plus the run of blue days in a row, and **"Skipped most"**, the doses missed
  most often over the 60 days.
- **The arrow ▴/▾ (PC1.15.7)** folds the card down to a single line (the face, the score and the blue-day count) so the Habits card comes back up the page; it stays folded next time.
- The record only counts days from when ticking began (`tickFrom`), so a new install starts with outlines and fills in as you tick; earlier days were only presumed taken and are not scored.
- Code: `logic/Vitality.kt` (the day and its lines), `logic/VitalityPoints.kt` (the shares, the allowance, the rank), `logic/Chores.kt` (recurring things from the tick history), `logic/Bonus.kt` (bonus schedule, the needed list), `data/VitalityStore.kt`, `ui/VitalityCard.kt`, `ui/VitalityPointsDialog.kt`, `ui/VitalityBonusDialog.kt`. (Points per supplement, the tally and More information: see the section after this one.) Tests: `VitalityTest`, `VitalityPointsTest`, `VitalityRecordTest`, `VitalityBonusTest`, `VitalityUiTest`.

## Points per supplement, the tally and More information (2026-11-27)

**Every dose has points, and the vitamins' share of the day is worked out from them.** The number shows **beside each supplement's name**, small and muted (**"+5"**, PC1.8.14.n; on the minimised row it sits inside the name's chip).
Defaults — **Vitamin D3 5, Vitamin D3 4,000 IU 5, Zinc 4, Vitamin K2 3, Creatine 3, Beef organs 3, Magnesium + B6 3, Omega-3 3, L-Theanine 2, Amino acids 2**, and **3** for anything you added with + (change it any time).
- **Earned only when taken, and counted once.** A tick is a state (taken / not taken), not an event, so ticking, un-ticking and ticking again can never add a dose twice. A dose that was **missed earns nothing**; one the allowance
  forgave counts as done (as before). A dose that is still to take today counts as "can still be earned", so the morning doesn't start at zero.
- **It still adds up to 100.** The vitamins part of a day is worth 50 of the day's 100 points (skin care 30, recurring things 20 — unchanged); inside it each dose has its share *by its points*, so Zinc (4) missing costs
  more than Amino acids (2) missing. If every dose were set to 0 they count the same, by number, rather than dividing by zero. Changing a dose's points **recalculates the whole 60-day record at once**.
- **Change them** in **More information** (below): **− / +** beside a supplement (0 to 10 points), and **"Use the usual"** puts every dose back. Only what differs from the usual is kept (`vitality.json`, key `points`).

**The tally (PC1.15.17)** is a compact strip under the companion: **Today** (the score out of 100), **7 days** (the points of the last 7 days that have a record, and how many), **In a row** (blue days in a row up to now),
**Rank** (the emoji and name), with a thin bar of how far the colour points are along the way to the next rank and "**16 points to 🥈 Silver**". It is always there; nothing else is explained in it.

**More information (PC1.15.16)** is a bar at the very end of the card — **closed until you press it** (▾/▴). Open, it shows, in this order:
1. **What the record shows** — plain sentences worked out only from what was recorded: a supplement **missed on half or more of the last 7 days it was due** ("Zinc was missed on 7 of the last 7 days it was due."); whether the last week
   scored **better, lower or about the same** as the week before (with both averages); **the gym** (a pattern of training most days with a low routine score, noted as *a pattern, not a cause*; or "No gym recorded in the last 7 days");
   **bad habits** logged in 14 days; and always last **"Sleep, food and running aren't recorded here, so nothing is said about them."** With **fewer than 7 recorded days** it says "Not enough days recorded yet (N so far) to say much"
   and nothing else. The gym and habits come from the phone, so they are left out when the phone's data is more than a day old.
2. **Worth doing** — at most three suggestions, most useful first: the supplement missed most (with its timing note), a prompt to review the routine when two or more were taken on under half their days, and skin care done on under half
   the evenings. Nothing is suggested when nothing is being missed, or when too few days are recorded.
3. **The supplements and their points** — for each supplement seen in the last 30 days: **− / +** and its points, then **For** (what it is for), **How sure** (the strength of the evidence), **Watch** (the NHS limits and the cautions),
   **When** (timing), **Not with** (interactions) and **If missed** (what missing it can mean). The notes are general (the same words as the ! popups and "Where I'm low"); a supplement with no note says so rather than inventing one.
- It is **general information, not medical advice**, and never a diagnosis; nothing says one thing causes another. Code: `logic/VitalityInsights.kt` (points, tally, notes, insights; unit tests `VitalityInsightsTest`), `ui/VitalityCard.kt`
  (`TallyBlock`, `MoreBlock`), `ui/VitaminsCard.kt` (`PointsTag`), `data/VitalityStore.kt` (`points`). UI test `VitalityMoreInfoUiTest`.

## The jelly phone — is the phone connected? (2026-11-27)

A chunky **90s "jelly" mobile phone** — translucent violet-to-blue plastic, a stub aerial, a speaker slot, a little green screen and a grid of keys — shows whether the phone and the PC are connected. It is drawn with plain shapes (`ui/RetroPhone.kt`, the **same file on the PC and the phone**; a test fails if they drift).
- **Connected:** a **neon green glow lights up the background** behind it (a soft round glow and wide fading strokes round the body, like the neon tick), the plastic is bright and the screen is lit with **signal bars**.
- **Not connected:** the plastic is dull grey-blue, the screen is dark with a dash and there is **no glow at all**.
- **On the PC** it is the **Phone button in the top bar** (PC0.8; it replaced the 📱). Connected = the phone is answering. **Redesigned 2026-11-27:** the word "Phone" under it is gone and the phone is **40 dp tall — it fills the bar** (it was 22 dp); the **ring of neon round the whole button is gone** and the neon is on **the phone itself** (`ui/PhoneStatusIcon.kt`, drawn over the shared jelly phone in its own 48 x 48 units, so `RetroPhone.kt` is untouched):
  - **Green (connected):** the jelly phone's own green glow round its body, a **neon tube round its little screen** (lit green with signal bars) and its **stub aerial lit green**.
  - **Yellow (paired, not answering):** a **yellow neon tube round the screen** (which stays dark), a faint yellow glow hugging the body, and the **aerial lit yellow**.
  - **No phone paired:** the dull phone, no neon at all.
  - **The aerial beats**, in the colour of the link, very slowly — one beat every 4.2 seconds, from nearly out up to full strength and back (a cosine, no jump) — so it is felt more than seen. (It stands still in the tests: `a2desktop.pulse=off`.)
  Press it for the Phone page; it is lit like the other buttons while that page is showing, and a screen reader hears "Phone: connected / not reachable / not paired". The phone's own jelly button (Calendar top row) is unchanged.
- **On the phone** it is on the **right of the Calendar's top row** (0.1.7; it replaced the 🎙). Connected = the Desktop link is running **and the PC asked for the phone's data in the last 2 minutes** (the PC does about every 30 seconds; re-checked every 10 seconds). Press it to open the **Desktop link** page.
- **The microphone moved to Settings** (☰ menu → Settings → **Ask Mimi**, 0.13.1): the 🎙 button there opens Ask Mimi (talk or type). The Ask Mimi launcher icon and its shortcut still open it directly.
- Code: `ui/RetroPhone.kt`, `ui/App.kt` (the Phone button), phone `ui/theme/RetroPhone.kt`, `ui/calendar/PhoneLinkButton.kt`, `link/LinkStatus.kt` (`linkConnected`), `ui/settings/SettingsScreen.kt`. Tests: `RetroPhoneTest`, interop `RetroPhoneParityTest` and `PhoneLinkButtonTest`, a page-level test in `CalendarEditsUiTest`, phone `LinkStatusTest`.

## Good habits and bad habits are worth points (2026-11-27)

The **⚙ button (PC1.15.4; phone 0.33.4)** now opens **"What is each habit worth?" (PC1.15.5; phone 0.33.5)**: every habit except the streak habit has **− / +** (PC1.15.5.n.1 / .2) around its number.
- **Below zero = a bad habit:** it costs that many points off the day it is logged, and cracks the companion's emoji. **−15 is the usual** (and what the habits that break your streak start at).
- **Above zero = a good habit:** it earns that many points on a day it is logged (up to **+30**; a day never goes above 100). Nothing is scored until you give it some — a good habit starts at 0.
- **0 = not scored.** Pressing **+** on a bad habit that is at −1 makes it 0, then 1 (a good habit); **−** from 0 or above does the reverse. The number is kept within ±30, per habit, on that device (the PC's and the phone's are separate, like the other Vitality settings).
- **"Use the default"** puts every habit back (the streak-breakers bad at −15, the rest unscored).
- Where it shows: the day's score; the day detail (**"Bad habits: 🍕 Takeaway (−20)"**, **"Good habits: 📖 Reading (+7)"**, or "(−15 each)" when they are all the usual); **"🌟 2 good habits this week (+12 points)"** under the companion; the bad-habit count and cracks as before.

**Improving or slipping.** Under the score and the mood line: **"▲ 8 a day better than last week"** (green), **"▼ 6 a day worse than last week"** (red) or **"→ steady"** (until 2026-11-30 it read "▲ 8 on last week") — this week's average score against the week before. It only appears when both weeks have at least 4 scored days (PC1.15.18; phone 0.33.18).
When you tick something and the companion's score **goes up**, it **cheers** for about a second: it pops bigger, a ring of light opens round it and sparkles fly out. When one is **taken back** and the score goes down, it **droops** for under a second (sinks, dims, a red ring closes in). It does nothing when the card is first shown or when the score doesn't change, and it is perfectly still afterwards.

**What would help most (PC1.15.19; phone 0.33.19).** One line in blue under the companion's "Today" line, from today's record only: while doses are still to take, **"Next best: Zinc +4, Creatine +3 pts"** (the biggest points first); once they are done, **"Today's plan is done; a bad habit cost 15 points."** or **"Everything on today's plan is done — a blue day."** Nothing when today has no record.
Code: `logic/Vitality.kt` (`habitPointsOf`, `habitDelta`), `logic/VitalityInsights.kt` (`weekTrend`, `coachLine`), `data/VitalityStore.kt` (`habitMagnitudes`, `setHabitPoints`), `ui/VitalityCard.kt` (the window, the cheer in `CompanionEmoji`). Tests: `HabitPointsTest` (desktop and phone), `VitalityCheerUiTest`, and the interop `PhoneVitalityContentTest`.

## The minimised Skin care and Supplements cards (2026-11-27)

Both cards **always start minimised** and open with an arrow. The same on the PC and the phone.
- **Skin care (PC1.5, arrow PC1.5.13; phone 0.23, arrow 0.23.5):** minimised it shows **three rows — last night (a small, faded row, 75%; "skipped" if it wasn't done), tonight (full size, with its tick), and tomorrow
  (small and faded; "rest" etc.)**. The arrow opens it to **the last two nights, tonight and the next two**. **The rows follow the day selected on the Calendar (2026-11-29):** press another day and the card is round that one (minimised: the night before it, its own and the night after; opened: two before, its own, two after), with its date at the top of the card — "TODAY", or "Fri 27 Nov" — as on the Supplements card.
- **Supplements (PC1.8, arrow PC1.8.12, row PC1.8.13; phone 0.24, arrow 0.24.8, row 0.24.9):** minimised it is **one row**: the name of the part of the day in its colour (MORNING first), then each dose due in that part as a **name
  to press** — pressing it **ticks it, with the ✓ drawing itself in** (about a quarter of a second; the neon-green ✓ with its glow). The row **stays on the morning until every morning dose is ticked**, then moves on to midday, the
  evening and training. A missed dose keeps its part of the day on the row so it can still be ticked late. A row too long for the card **scrolls sideways**. The arrow shows the full list (ticks on the right, as before).
  Each name carries its muted points ("+4"). A day still to come shows the names without ticks.
- **The tick** (PC `NeonCheck`, phone `NeonCheck` in `theme/NeonTick.kt`) is the PC's glowing neon ✓ everywhere on both apps now: the Skin care and Supplements cards, the Journal's Upcoming list, and the habits list on the phone.
  A ✓ that is already ticked when it first appears is simply there; only a tick made while you watch draws itself.
- Code: `logic/SupplementStrip.kt` (`openSlot`), `ui/ExpandToggle.kt`, `ui/VitaminsCard.kt` (`SupplementStrip`, `SupplementChip`), `ui/SkinCareCard.kt` (`skinWindowRows`, `skinRowLook`). Tests: `MinimisedCardsTest`, phone `SupplementStripTest`,
  `SkinWindowTest`.

## The Vitality card and these cards on the phone (2026-11-26, 11-27)

The phone shows **the same Vitality card (DevId 0.33)** above the Information box on the Calendar page, drawn from the same rules (`vitality/` package — `Vitality.kt`, `VitalityPoints.kt`, `Bonus.kt`, `LowSpots.kt`, `VitalityInsights.kt`
are word-for-word copies of the desktop's apart from the package line; the interop test fails if they drift): the companion, the tally (0.33.17), what's needed, the bonus things, the 60 squares (four rows of fifteen), where I'm low
(0.33.15) and **More information (0.33.16)** with the supplements' points (− / + are 28 dp for a thumb). The phone's settings (which habits are bad, the bonus things, the fold, the supplement points) are kept **on the phone only** — the
desktop has its own, and the two are not synced. A finger on the Calendar's month grid **scrolls the weeks smoothly** (see "The phone's month grid scrolls smoothly"); the menu no longer opens by swiping left.

## Reference mode (the Dev mode switch)

The **Reference mode** switch in the top bar (it was called Dev mode until 2026-11-20; the code still says "dev") (just before the 👾 button and Phone, with its **Copy all** button beside it) puts a small numbered label on every group of
information on screen, so a change can be asked for by its number — e.g. "change **1.4** (the Journal
card)". It is off when the app starts. **Since 2026-11-21 there is one label per section** — a card or panel (`1.4` the Journal card, `1.5` Skin care, `1.8` Supplements, `1.2` the month grid …) or a pop-up window (`1.5.10`) — and **not one for every button, tick or row inside it**: you give the section's number and say in words which part of it you mean. A label is only its number — `1.4` — with no
letters, no "PC" and no name, drawn **half see-through** (it goes fully bright while you point at it). This guide and the
code still write the numbers as `PC1.4`; the `PC` is just their written form and is not shown or copied any more.
- **Numbers:** (the numbers of the parts inside a section, like PC1.4.9.1 below, still exist — tests and these notes use them — but are no longer shown on screen) `PC` + page + group, by the order of the pages in the top bar — PC0 the app frame (menu, switch,
  no-data card, the 👾 button PC0.5; the 👾 card is PC1.14 on the Calendar), PC1 Calendar, PC2 Gym, PC3 Dreams, PC4 Skin care, PC5 Life, PC6 Phone, PC7 Jobs, PC8 Connect Gmail (the view behind the Jobs header's Connect button — it is not in the top bar) — and a third number
  for a part inside a group (PC1.4.3 is the habit buttons inside PC1.4; PC1.4 is the Journal card — it was the Tasks card until 2026-11-21 —: Add task PC1.4.5 and the date PC1.4.2, the habits, the Recurring row PC1.4.9, then the Upcoming list PC1.4.7; PC1.4.6, the day's table, is retired and its number not reused). The `PC` keeps them apart from the
  phone app's own numbers (0.14, 2.1 …). A removed group keeps its number unused (PC0.3, the bottom status bar,
  and PC1.3, the Calendar's colour legend, are gone; so are PC1.4.1, PC1.4.2 and PC1.4.4, the Selected day card's streak line, work-times line and old Events list (the day's events and tasks are back as the table PC1.4.6, its rows PC1.4.6.1, PC1.4.6.2 …); so are PC1.12 and PC1.13 (with PC1.13.x), the old Check-in card and the Daily Check-in, the parts of the long Skin care and
  Vitamins cards (PC1.5.1–1.5.4, PC1.8.3, PC1.8.5) and, until you press More, PC1.8.2 and PC1.8.4 with its PC1.8.4.1 and PC1.8.4.2; the card is PC1.8 "Supplements card", and each supplement's tick is PC1.8.1.1 to PC1.8.1.10 (its ! PC1.8.7.1 to PC1.8.7.10; the ones you add start at 101 in both; PC1.8.8.n, the removed Take button, is retired) and each time of day's group is PC1.8.11.1 (Morning) to PC1.8.11.4 (Around training); PC1.7, the Upcoming card, is gone — its list is part of the Tasks card as PC1.4.7, its items PC1.4.7.1, PC1.4.7.2 … in due order) so an old reference never points
  at something else. PC7.3 (Gmail setup) and PC7.6 (add a mailbox) moved to the Connect page as PC8.3 and PC8.5, so PC7.3 and PC7.6 are retired; the Jobs page is now PC7.1 header (its Connect Gmail button is PC7.1.1), PC7.2 status filter, PC7.8 the one "Your jobs" table (it was "Jobs in your folder"; PC7.9, the separate "Found only in your email" table, is retired and never reused), PC7.10 the selection bar that floats at the bottom while jobs are ticked (PC7.4, PC7.4.n, PC7.5 and PC7.7, the old mailbox cards, "no email yet" card and mail strip, are retired); the Connect Gmail
  view is PC8.1 header (its Back to Jobs button PC8.1.1), PC8.2 connection status, PC8.3 setup, PC8.4 mailboxes (PC8.4.1 …), PC8.5 add a mailbox.
- **Click a label** and just its number is copied, e.g. `1.4` (the label turns green for a moment; it never grows or says "Copied"). On each row of the day's table (PC1.4.6.n) and of the Upcoming list (PC1.4.7.n) the repeat symbol is PC1.4.6.n.1 / PC1.4.7.n.1 (only on what repeats) and the pen is
PC1.4.6.n.2 / PC1.4.7.n.2 (tapping a repeat symbol opens its list of days, PC1.4.6.n.1.k / PC1.4.7.n.1.k, k = the kind of day, 0 = the date itself); the "Which day?" part of the Add and Edit task windows is PC1.4.10 (its button PC1.4.10.0, its list PC1.4.10.1.k) and of the Edit event window PC1.4.11 (PC1.4.11.0, PC1.4.11.1.k); the "Make it repeat" window (the pen on something done once) is PC1.4.12, with its own Which day? at PC1.4.12.1 (PC1.4.12.1.0, PC1.4.12.1.1.k); PC1.4.5 is now the one Add task button (its second half, Add event, is gone) and PC1.4.8 the "Mark as done" part of the edit window. The pencils on the Skin care card are PC1.5.7.1, PC1.5.7.2 … (one per row) and the choices in their
list PC1.5.8.1 … PC1.5.8.6 (PC1.5.8.0 is "Follow the plan again"); on the Phone page PC6.2.1 is the changes waiting for the phone, PC6.2.2 the
notes about changes the phone kept its own way, PC6.2.3 the pairing code. **Copy all**
  (under the switch) copies every label on screen (so, every section), in number order, one per line as the number, the page and the name (`1.5 — Calendar › Skin care card`) — the one place the names still appear.
- **Pointing at a label** outlines the group it names and makes the label fully bright; it does not widen or change its text.
- **It never moves anything:** the labels are drawn in one separate layer above the app, and each group only
  reports where it is. They sit in the gaps just above a group (or in the empty right-hand end of a line), and
  the layout, sizes and colours underneath are identical with it on or off (checked pixel by pixel in the tests).
- To give a new group a number: put `Modifier.devRef("1.14", "Name")` on its modifier chain
  (`ui/DevMode.kt`); a test fails if two groups share a number.

## The top bar: Reference mode button, settings drop-down, Phone ring (2026-11-26)

- **Slimmer:** the bar is **46 dp** tall (it was 64), with smaller emoji and labels, so the pages get 18 dp back.
- **Reference mode (PC0.2) is a plain button now**, not a switch with its name under it. Press it and the numbered labels appear and **a line of white neon lights up along the button's bottom edge**; press it again and
  the labels and the light go out. While it is on, **Copy all** (right of it) copies every label. It stays in the bar, **not** in the settings list.
- **⚙ Settings (PC0.9), all the way to the right** (after Phone): it **drops a panel down from the right edge** (PC0.10) — **only as tall as its items need**, narrow, with a **cool blue-white neon tube and haze** and a short
  drop-down animation. Today it holds two settings: **Start with Windows** (PC0.7; the switch is PC0.7.1; it moved here from the bar) and, since 2026-12-01, **Copy data** (PC0.10.1 — see "Copy data" below). A click anywhere else, or on the ⚙ again, puts it away; more settings will be rows in the same panel.
- **The Phone button (PC0.8/the jelly phone)** — until 2026-11-27 it was a little smaller (22 dp) with **a ring of neon round the whole button**; that ring is gone: the neon is now on the phone's screen and aerial (see "The jelly phone" above).

## Copy data: your habit data, ready to send (2026-12-01, both apps)

Both apps can put your recorded habit data on the clipboard **in the shortest form possible**, so you can paste it to an AI. It is the same text on both.

- **On the PC:** the **⚙ Settings** panel (PC0.9 → PC0.10) has a **Copy data** drop-down (PC0.10.1). Press its title and two rows open: **Copy with prompt and data** (PC0.10.2), with a **pencil** at its end (PC0.10.3) that opens
  the prompt to edit — a small window (PC0.10.6) with a box (PC0.10.7) that **saves as you type**, **Done** (PC0.10.99) puts it away — and **Copy data** (PC0.10.4), the data on its own. A press copies, and a line under the rows
  (PC0.10.5) says what was copied and how many characters. Until the phone has sent its data there is nothing to copy, and it says so.
- **On the phone:** the ☰ menu's **Copy Prompt** is now **Copy data** (0.6.1) with the same two rows — **Copy with prompt and data** (0.6.2), with the pencil (0.6.3) that opens the prompt, and **Copy data** (0.6.4). The separate
  **Edit Prompt** and **Prompt Settings** rows are gone (the pencil replaces the first). The Prompt Settings page is still in the app's code but nothing opens it now, so what it had saved stays as it was.
- **What is copied (the shortest form):** *2. Calendar Habit Data* — every habit, then ONE line of every date it was recorded on (the streak habit's days derived the way the Calendar shows them); *3. Habit Summary* — a line per
  habit (current streak or last time, total, and the 2-week / 90-day / goal progress where the habit shows them); *5. Events* — newest first; *6. Gym Workout Data* — newest first, each exercise's weight for every set and what it
  was last time (a run: its distance, time and pace). **With the prompt**, "1. AI Prompt" comes first: the analysis instructions (the phone's own, word for word), then *My specific request:* and the text from the pencil
  (left out when blank).
- **The PC's copy is a port of the phone's** (`logic/InsightsPrompt.kt`; the interop test `InsightsPromptParityTest` fails if the instruction texts ever differ) and leaves out two sections the PC has no data for — Habit Notes (off by
  default on the phone too) and Mobility; the PC's events have a start time but no end time or description, and its workouts have no rest time or "New Weight". The PC's request text is its own (kept in `copy-data.json` in
  `%APPDATA%\a2-desktop`); the phone keeps its own.

## The Vitality card in three sizes (2026-11-26)

The arrow on the Vitality card (PC1.15.7) steps **one row → summary → everything → one row**. **One row**: the face, the score, the blue days and the rank on the title line. **Summary**: the companion with its animation and score, the
rank line and "Today: x of y taken", the **points tally** (today, 7 days, in a row, rank), **"Not taken lately: …"** (the doses missed most, PC1.15.21), **what is needed now** (the first three), and the **last fortnight's
squares** in one row (PC1.15.22). **Everything**: as the card always was. The ⚙ on the card (PC1.15.4, same button as the Supplements and Skin care cards') opens **Vitality settings** (PC1.15.5): **How the card opens**
(chips **One row / Summary / Everything**, PC1.15.5.91–93; kept in `vitality.json`, the card opens as everything until you choose) and **What is each habit worth?**. The arrow changes the size only for that visit.
The phone's Vitality card has the same three sizes (its ⚙ window is 0.33.5, chips 0.33.5.91–93).

## The Vitality score, where the points go, and his moods (2026-11-30)

*Asked (voice, garbled): "improve the Vitality so it is easy to understand — remove the percentage, add the score as a number even if it goes from 100 to 10,000, so we can understand where I'm losing points and gaining points — and show the
previous states of the emoji and where he can improve, slowly fading better and slowly fading worse."* **PC first; the phone got it later the same day** — see the section after this one.

- **No percentages.** The big "72%" is gone, and so are the % in the day's line ("Tue 24 Nov · 75 points"), the goal ("blue days (90+ points)") and the key. The rank's points are now called **rank pts** (they come from the colours of the squares), so they are not mixed up with the score.
- **The score (PC1.15.23)** is a plain number with a comma, **out of what the stretch could have given** (560 / 700 — see the next section): every recorded day's points added up, a perfect day being +100. The default stretch is the week; **All** counts every day since the record began (it counts back to
  when ticking began, up to three years), so it keeps climbing and can reach thousands.
  **Today counts only what is done so far** — a vitamin still to take, or tonight's skin care, earns nothing until it is ticked (the squares and the face still count them as coming, so the day isn't red at breakfast): the card says "+51 points so far" and the tally's
  **Today** figure says "49 to earn". Under the number: *Radiant · averaging 92 a day* (the face follows the average of the last 7 days) and ▲/▼ how many points a day better or worse than the week before.
- **Where the points go (PC1.15.26, in the full card)** — for the last 7 days: **▲ Gaining** (what earned points: each dose taken, the skin care, the recurring things, the gym, good habits), **▼ Losing** (what was missed — the dose, the evening's skin care, a recurring thing late or overdue,
  each at what it would have earned — and what each bad habit cost) and **◔ Still to earn today**; each thing once with its points and "×3" for the number of days, biggest first (the first five, then "…and N more"). A forgiven miss (the allowance) is not a loss, and a day already at 100 gives
  the gym nothing more. The lists add up to exactly what the day banked (unit-tested over a grid of days), and a line under them says so (PC1.15.26.4): *"607 earned − 15 taken off by bad habits = 592 banked"* — the bad habits' costs are the only thing under
  Losing that comes off the score; the rest of Losing is what was never earned.
- **How he's been (PC1.15.24)** — his face on each of the last 7 days (each day's face is the average of the 7 days up to it), today at the right in full and each day before it a little fainter. **Where he can go (PC1.15.25)** — all six faces from the worst to the best with the average
  points a day each begins at (0 · 15 · 35 · 55 · 75 · 90), his own in a ring and the others **fading the further they are from it, worse to the left and better to the right**; underneath, what it takes: "▲ Strong from an average of 75 a day — 3 more a day to get there", "▼ Run down under 55 a day —
  you are 18 above that". Both are in the summary and in the full card (not in the one-row card).
- **A stray point fixed:** when a day's 100 points were shared out in whole numbers, one point could land on a part that had earned nothing (no vitamin taken, skin care done: 38 instead of 37). It no longer does, so a day's score and its lines always agree.
- Code: `logic/VitalityScore.kt` (banked points, the score, `pointMoves` / `pointMovesOver`, `moodTrail`, `moodLadder`, `moodHints`; unit tests `VitalityScoreTest`), `ui/VitalityCard.kt` (`MoodBlock`, `MovesBlock`, the headline), `ui/VitalityPointsDialog.kt` (the ? window now explains the score,
  where the points go and his moods). UI tests `VitalityScoreUiTest`.

## The score out of what it could have been, and each day's points on the Calendar (2026-11-30, later the same day)

*Asked (voice, garbled): "make the point system out of — the points I have gathered out of maybe 1,000, 100 or 500, whatever fits best for how I want to improve, like those three months; do the scoring properly; and on the Calendar show in each date how many plus or minus points
it has gathered; out of different days — within three days or one week — and port it to the phone as well."* **PC and phone.** (The phone also got the earlier round — the score, where the points go, his moods — in the same update: it had none of it before.)

- **The big number is "points gathered / points that stretch could have given"** (PC1.15.23, what it is out of PC1.15.23.1; phone 0.33.24 / 0.33.24.1), e.g. **560 / 700** with a thin bar under it (how much of it you have) and *"points in the last 7 days"* under that. Every day is worth up to 100, so
  the stretch decides what it is out of:

  | Button | Days | Out of |
  |---|---|---|
  | **Today** | today | 100 |
  | **3 days** | the last 3 | 300 |
  | **Week** (the one it opens on) | the last 7 | 700 |
  | **Month** | the last 30 | 3,000 |
  | **3 months** | the last 90 | 9,000 |
  | **All** | every day since the record began | 100 × the days (it says *"points since 13 Oct"*) — it keeps climbing |

  The six buttons are under the bar (PC1.15.27, button n = PC1.15.27.n; phone 0.33.28 / 0.33.28.n); the one you press is lit and **kept for next time** (PC `vitality.json`, field `period`; phone the Vitality settings). On the phone they wrap onto two lines beside the companion.
  *500 and 1,000 are not buttons:* they would be 5 and 10 days — a stretch between the 3 days and the week, and one after it — say if you want either; it is one line in `VitalityPeriod`.
- **A day with no record isn't counted against you.** Before you began ticking a day is neither earned nor missed, so "Month" on a record that began 10 days ago is "800 / 1,000", not "800 / 3,000" (the score is out of what could have been *recorded*). Nothing recorded at all: a dash and no "out of".
- **Today counts only what is done so far** (as before): a dose still to take, or tonight's skin care, earns nothing until ticked, and the card says *"+51 points so far"* — the tally's **Today** figure (PC) says "49 to earn" while some are left, else "of 100", and **7 days** says "of 700".
- **Each day's points on the Calendar:** every day with a record shows **+N** in green — what it banked, out of 100 — and, if it fell short, **−M** in red — what it lost (a vitamin missed, the skin care not done, a bad habit; **not** counting what today can still earn). On the **desktop** they are at the right of the day's cell (PC1.2.4,
  hidden when a window is so short that the cells have no room, and fainter on days of the neighbouring months); on the **phone** at the **top right** of the cell with the task emoji pushed down under them (8 sp; the cell was made no taller). Days before ticking began, and days still to come, show nothing. Today shows what it has banked so far.
- **"Score up to this day"** (PC1.15.3.1; phone 0.33.3.1): press a day (or point at one, on the PC) and, under its line, the card says what the score had added up to by the end of that day — the running total.
- **The face is still the last 7 days' average** ("Strong · averaging 80 a day"); only the number follows the stretch you choose.
- **A fix for the phone:** the phone's record used to hold only the last 60 days; the score needs every day since you began, so it now goes back as far as ticking began (60 days at least, three years at most) — the squares, the rank and "where I'm low" still use the last 60.
- Reference numbers on the phone (new): **0.33.24** the number, **0.33.24.1** what it is out of, **0.33.25** his trail, **0.33.26** the ladder, **0.33.27** where the points go (.1 gaining, .2 losing, .3 still to earn, .4 how the week adds up), **0.33.28** the six buttons (.1–.6), **0.33.3.1** the running score.
- Code: `logic/VitalityScore.kt` (`VitalityPeriod`, `periodScore`, `cellPoints`, `runningTotals`; the **same file** on the phone as `vitality/VitalityScore.kt`, checked word for word by `PhoneVitalityContentTest`), `data/VitalityStore.kt` (`period`), `ui/VitalityCard.kt` (`rememberVitalityRecord`, `PeriodBar`, `PeriodChips`),
  `ui/CalendarPage.kt` (`CellPointsLabel`); phone `ui/vitality/VitalityContent.kt`, `ui/calendar/VitalityCard.kt` (`buildVitalityRecord`, `rememberVitalityRecord`), `ui/calendar/DayCellBody.kt` (`CellPointsLabel`), `ui/calendar/CalendarScreen.kt`. Tests: `VitalityScoreTest` (both apps), `VitalityScoreUiTest`,
  `CalendarPointsUiTest`, the phone's `VitalityDataTest` / `VitalityRepositoryTest` / `ConsistencyTest` / `CalendarPointsWiringTest`, and in this project `PhoneVitalityContentTest` / `PhoneCalendarSectionsTest` (the phone's card and cell drawn at phone size; pictures in `build/test-shots`).

## The companion is a mini animated character (2026-12-01)

*The companion on the Vitality card plays short animated clips that change with how the days are going.* **PC and phone.** The pose library itself is not part of this public repository (it was made from a personal recording); without it the companion shows the emoji.

- **What it is.** The companion in its ring (PC1.15.1, phone 0.33.1) plays **short looping clips of a character** from the pose library: its head and arms on the card, fading out at the waist. The recording had about 45 poses; **28 are saved as clips** (flex, jump for joy,
  laughing with hands on the cheeks, power stance, thumbs up, heart hands, finger guns, salute, wink, hands on hips, leaning wink, hands behind the head, waving, standing easy, thinking, arms crossed, shrug, doubtful, rubbing the head, unimpressed, hand over the mouth, hands together,
  cheeky with the tongue out, hand in the pocket, finger on the lip, hands under the chin, fidgeting, hands behind the back).
- **More emotions from the same poses.** A *look* is a clip dressed for a feeling — drained of colour, tinted blue or red, tipped over, trembling, with a bead of sweat, Zs, dizzy stars, hearts, steam or the red anger mark. **33 looks** come from the 28 clips.
- **What he plays** (each look runs two times through, then the next fades in; a mood's looks go round in this order, which is about half a minute for the busiest):

  | Situation | He plays |
  |---|---|
  | **Radiant** (90+) | laughing, power stance, thumbs up |
  | **Strong** (75+) | proud hands on hips, salute, cool (hand in the pocket), hands behind the head |
  | **Steady** (55+) | standing easy, thinking, easy (hands behind his back), "hmm" (finger on his lip) |
  | **Run down** (35+) | shrug (a little greyer), nervous (fidgeting, sweating), doubtful, stressed (rubbing his head, sweating) |
  | **Drained** (15+) | worried (hands together, blue, sweating, trembling), "please…" (hands under his chin, blue, sweating), "oops" (hand over his mouth, blue, sweating) |
  | **Out cold** (under 15) | woozy (grey, tipped, dizzy stars), collapsed (lying on his side, Zs, slow) |
  | **Asleep** (nothing recorded yet) | dim, hands behind his head, Zs |
  | **A gym day** | flexing (with the gold bolt as before) |
  | **3 or more bad habits this week** | angry whatever his mood: grumpy / fuming — red, steam, the red anger mark |
  | **A tick lifts the score** | the jump for joy, once (with the ring of light and sparkles as before) |
  | **A tick is taken back / the score falls** | the "oops", once (with the red droop as before) |

- **How bad the habits are getting.** Every bad habit this week puts a **rain cloud over his head**, darker and with more rain each time, up to **a storm with lightning at four**; at three he is angry; the red edge round the ring that throbs is still there.
- **How many points you are losing.** When today's points change (a dose ticked, a bad habit logged, something taken back) the change **floats up over him and fades: "+10" in green, "−15" in red**.
- **Saved.** The poses are a library — `manifest.json` and one sprite sheet per clip, 2.6 MB all told — in `src/main/resources/poses` (desktop) and `app/src/main/assets/poses` (phone), the very same files. Which looks each situation plays is in `manifest.json` (written in `tools/poses/looks.json`);
  change it, run `finish_pack.py`, rebuild: no code. New poses from a new recording: `tools/poses/README.md`. If the library is missing the card keeps the old emoji (desktop) / drawn man (phone).
- **Not changed:** the faces in **How he's been** and **Where he can go** are still the small emoji faces — they could be his poses too (say so).
- Code: `logic/PosePack.kt` (the rules: situation → looks → the picture at a moment; unit-tested on a tiny library worked out by hand), `ui/PoseAvatar.kt` (the drawing, the extras, the rain cloud; `PoseStill` draws one look), `ui/PoseResources.kt` (reads the jar), `CompanionEmoji` in `ui/VitalityCard.kt`; on the phone `vitality/PosePack.kt`,
  `ui/vitality/PoseAvatar.kt` (the same files apart from the package lines), `ui/calendar/VitalityCard.kt` (reads `assets/poses`), `CompanionEmoji` in `ui/vitality/VitalityContent.kt`. Tests: `PosePackTest` (both apps), `PoseAvatarUiTest` (every situation draws him, the moods are told apart, a
  tired one has less colour, the cheer and the "oops" play their clips, the cloud darkens, anger from three, Zs, the points float, he moves and fades into the next look, the whole app shows him), `PoseWiringTest` (phone), `PhonePoseAvatarTest` (the phone's files at phone size, and that the two apps have the same code and the same files);
  pictures in `build/test-shots` (`pose_looks.png` is all 33 looks, `pose_companion_states.png` the ring, `phone_pose_companion.png` the phone's, `pose_movie.png` him moving).
- **It is your likeness:** keep `poses/` out of any public push (see `tools/poses/README.md`).

## The Vitality card, the To do box and the calendar's lines (2026-12-01, second round, both apps)

*Asked (voice, three dictations in one message). My readings are flagged.*

**The Vitality card (PC1.15 / phone 0.33)**
- **The day you press is on the card.** A block at the very top (PC1.15.30 / 0.33.30) says what the day selected on the Calendar was: its heading ("Today · Tue 1 Dec", "Yesterday · …"), the points it banked in green (+85) and what it fell short by in red (−15), then each thing that earned points in green and each thing that lost
  them in red (the vitamins, the skin care, the repeating things, the gym, good habits, "Missed: …", "Bad habits: …"), and the score added up to that day. Press another day on the month and the block changes with it.
- **Gone:** the last-14-days row, the 60 squares and their key, the "9 blue days in 60" line and goal, the "in a row" blue days and the 🔥, the rank ("29 rank points to Bronze"), the rank bar, the colour tally and the big number with its six period buttons. (PC1.15.2, .3, .10, .11, .17, .21, .22, .27 and phone 0.33.2, .3, .10, .17, .22, .23, .24, .28 are retired.)
- **Points at a glance — four tiles** (PC1.15.31 / 0.33.31): **Today** (what you have collected, out of 100, with how many are still to earn), **3 days** (out of 300), **7 days** (out of 700) and a fourth that goes through **a month (3,000), 3 months (9,000) and All** each time you press it. Each has a thin bar.
- **To do next — one panel instead of scattered lines** (PC1.15.32 / 0.33.32): **⏳ Not taken lately** (the doses missed most, as small red tags), **📌 Needed now** (the recurring things such as the 10% water change, the doses still to take, tonight's skin care, the bonus things) and **🔧 What to change** (the biggest things this week lost: "Take 💊 Zinc +12 a week",
  "Stop 🍬 Sweets +45 a week", and where that would put him: "→ about 78 a day: 🙂 Strong"). The short version of the card lists a few of each.
- **Two small portraits at the corners of the companion:** top left **how he was a week ago** (PC1.15.33 / 0.33.33, the mood of the week before the last seven days; nothing until there is one) and bottom right **how he could be** (1.15.34 / 0.33.34: the week with the biggest losses put right — *"if I start taking X and stop Y"*).
- **His portrait follows the score smoothly**, not only in six steps: inside each mood the lower the score the greyer and darker he is, the higher the brighter (`fine` in `PoseAvatar`; the middle of a mood leaves each look exactly as it was).
- **Fewer, better-chosen poses** (my reading of "use only some of the poses that make sense"): radiant = laughing, power stance, thumbs up; strong = proud, salute, cool, chilling; steady = standing easy, thinking, hands behind his back, "hmm"; run down = shrug, nervous, doubtful, stressed;
  drained and the rest as before. The flirty/silly ones (heart hands, finger guns, cheeky, leaning wink, waving, arms crossed outside anger) are no longer played for a mood but are still saved (`tools/poses/looks.json`).
- **Points climb 1 → 2 → 3** (both apps now): the first time in a week something is worth its usual points, the **second twice that, the third three times**; a small thing stops at ×3, one worth 12 points or more climbs to ×4 and 20 or more to ×5 ("by what it costs"). A bad habit that costs 15 falls −15, −30, −45, −60. The same for the gym (10, 20, 30) and
  the repeating things done on time run after run (6, 12, 18). It was ×1, ×1.5, ×2, ×2.5 on the phone only. **Streak** (the streak habit) now earns points that **grow the longer the run goes on: 2, 4, 6, 8, then 10 a day** — a day with a bad habit on it is not Streak and starts the run again. (My reading of "when I'm so bored the points should increase": "streak".)
  The "How points work" window (?) says all this with the real figures.

**The To do box** (it was "Upcoming" on the desktop and "Tasks" on the phone: one name now, **To do** — say if you prefer "Upcoming")
- The "1 recurring thing is resting…" line is gone. A **drop-down arrow at the top right** (PC1.4.16) shows the whole list, with what is resting and far-off events dimly under **Later**.
- **Events** (a friend, an errand, sport, a massage, homework): the **＋ at the bottom** (PC1.4.17 / phone 0.14.8) adds one with a date (the day selected), an emoji and a name. It shows in the list **dim from about 2½ weeks before and at full strength from a week before** (17 and 7 days).
- **Always in the list:** in the ⏳ window (PC) or the **✎ pencil** (phone 0.14.6 → "Reminders") each repeating thing has − / + days and **∞ = always** (dim until a week before it is due, then brighter): so the 10% water change can stay in the list continuously. (A haircut that moves to the next free day is the task's *smart day* choice, as before.)
- **The recurring emoji row is at the bottom of the To do box** (PC1.4.9 / phone 0.14.7) with the ＋ beside it; it left the Journal.
- **Phone:** the To do box is the whole width, the **Skin care** box is under it (the day and its date, short, at the left with an arrow each side; the evening's product — or "Rest night" — at the right, then the tick; a ✎ in its heading to change the product, the same choices as holding its name), then the **Journal** (habits only: the duplicate "Repeating" part, 0.35.3, is gone), then the **Habits** (0.3 — now a row of emoji with no list: press one and its figures come up under the row, no box), then the Supplements and the Vitality.

**The calendar**
- **The green square on the 30th:** it was the 👾's green ring (and the 👾) on the day off you had picked — 30 November, which has passed. A day that has gone gets no ring and no 👾 now.
- **A gap at the month line** (both apps): the cells either side of the white line (the last days of one month and the first of the next) are smaller on the edge that faces it by `MONTH_LINE_MARGIN_DP` (desktop 5, phone 7), so the line has air on both sides. *"2 centimetres each side, 4 in total" can't be meant literally — this is about 2 mm; it is one number to make bigger or smaller.*
- **Phone:** the **jelly phone** has lost the ring of neon round it (the glow behind the phone stays); the **👾 chip** has no green box any more — when the countdown is showing a **purple glow** comes up behind the 👾; a **fling of the month grid is carried about two months (8.5 rows) at most** and then it rests, a second fling goes on from there.
  (I can't feel the smoothness on a phone that isn't connected: the logic is tested, the feel is for you to say.)

**Not done in this round** (said plainly): the **custom supplements added with + on the PC (Wellman, Clove water, Ashwagandha…) do not reach the phone yet** — that needs a new wire format, phone storage and screens, and is the next piece of work. "Get rid of the 0.33" was left alone: 0.33 is the phone's Vitality card, which would take the whole card away — say if that is what you meant.

## The Calendar's heading (2026-11-27)

The big heading at the top of the month grid (it used to say just "November 2026") now says **today in full while the month in view is the current one**: **"Friday 27th November (11) 2026"** — the day of the week, the date with its ordinal ending (1st, 2nd, 3rd, 4th … 11th, 12th, 13th … 21st, 22nd, 23rd), the month's full name, **in brackets the month's number in the year** (November = 11, no leading zero) and the year. Scroll to **any other month** and it says **"December (12) 2026"** (a weekday and a date mean nothing for a whole month). Clicking it still opens the year.
It is longer than the old heading, so **it is made smaller to stay on one line beside the ‹ Today › Year buttons** (never under 14 sp; in a window too narrow even for that the buttons drop under it, as before), and the header keeps the height it had, so **the month grid does not move**. (`calendarTitle` in `ui/CalendarTitle.kt`, the option `fitBesideControls` of `PageHeader` in `ui/Components.kt`.)

## Habit neon on the calendar's days (2026-11-26, redesigned 2026-11-27)

A day on the month grid on which you did a habit wears **two thin neon lines INSIDE its cell — one near the left edge, one near the right — in that habit's colour** (a green habit gives green lines). With **several habits** each line is **shared out equally,
top to bottom, between their colours** (two habits: half and half; three: thirds; up to six, each colour blending into the next only where they meet — `habitLineStops` in `ui/NeonFrame.kt`). Each is a thin crisp tube with a soft haze that glows into
the cell, shown **at half strength** (`HABIT_NEON_BRIGHTNESS` = 0.5 — a bit lower than the ring it replaces, which the 2026-11-26 version drew round the border). They stop short of the rounded corners and sit further in on today (clear of its frame) and on the selected day.
It is drawn instead of shading the cell; the shading a day with work times gets is unchanged, and the little habit dots are still there. The phone's day cells are unchanged (this is PC only).

**Finding today (2026-11-27, white frame thinned 2026-11-28).** Today's cell has a **neon frame**: **white when the day has a habit's colours inside it** (so it can't be lost among, or mistaken for, them) and the **red** one it always had when the day has **no
habit at all**. **Since 2026-11-28 the white one is a thin line going round the edge of the cell's border** — the tube is 0.6 of the red one's thickness (about 1.8 dp with a 0.84 dp white core, it was 1.8 times: 5.4 dp), its glow 0.9 of the usual width at half strength
(it was 1.5 times as wide), and the habit lines sit 2 dp in from the edge (they were 7 dp, clear of the thick frame): the constants are `NEON_TODAY_WHITE_TUBE_THICKNESS` / `NEON_TODAY_WHITE_GLOW_THICKNESS` / `NEON_TODAY_WHITE_GLOW_BRIGHTNESS` in `ui/NeonFrame.kt` and `HABIT_LINE_INSET_WHITE_TODAY_DP`. The phone's matches (see "The phone's Calendar page, tightened"). **Dimmer and bigger, 2026-11-28** ("the white light brightness down, slightly a bit less … it should already be slightly bigger"): the white tube is at 0.62 of its strength (it was 0.95) and its glow 0.32 (it was 0.5) —
the phone's line `TODAY_WHITE_TUBE_ALPHA` 0.62 and glow 0.65 of the first version's — and **today's cell is always a little bigger than the others**: 4% wider and 3% taller (`TODAY_REST_GROW_X/Y` in `ui/TodayPulse.kt` on the PC, `TODAY_REST_SCALE` 1.04 on the phone), pulse or no pulse. (note that on a day with nothing else recorded the phone's streak habit shows by itself, so on most days there is a colour and the frame is white; to have it white always, `whiteToday` in `ui/CalendarPage.kt` is the one line). **Every ten to fifteen seconds** — a different wait each time —
today's cell **swells a little more** (3.5% wider and 2.5% taller on top of its always-bigger size), **the two cells beside it in its week give way** (2% narrower, fixed at their far edges), and it **sways gently** (about a dp and a half to and fro, a step every 0.22 s, dying away), then everything settles back — **slow and soft since 2026-11-28 ("much slower, not too intrusive to the eye"):** the whole pulse takes about 4.6 seconds (it was 1.1: swell 1.3 s, sway 1.5 s, pause 0.3 s, settle 1.5 s, every part eased in and out), and it used to swell 10% and 7%, narrow the neighbours 6% and shake 3 dp every 45 ms; it is drawn with a graphics layer, so nothing else on the page moves.
(`ui/TodayPulse.kt`; the tests switch it off with the `a2desktop.pulse=off` system property — `fast` makes it every 120 ms, for the test of the pulse itself.)

## One standard for buttons and ticks, and the cards' settings window (2026-11-26)

**One look for every small control.** The **tick** is always the neon green ✓ in a 24 dp square (`NeonTick`; the phone's `NeonTick` is the same); the **card button** is always a 24 dp round button, white at 12%, with one glyph — the ⚙, the ▾/▴ arrow, the ?, the ⏳ (`CardButton`; 30 dp on the phone, where a finger needs more); the **emoji button** is always the 34 dp rounded square (habits, recurring things); **points** are always a small muted tag (`PointsTag`: **+5**, a red-tinted **−15**, **0** for something that isn't scored).

**One ⚙ on both cards.** The Supplements card's **+** and the Skin care card's **⚙** are now the **same ⚙ button** (PC1.8.6 and PC1.5.9). Either one opens **one window** (PC1.17, "Supplements and skin care"):
- **How the two cards are shown** (PC1.17.3 / 1.17.4): **Always full size** — the whole list is always there and there is **no arrow** (your choice; it is the default now) — or **Minimised** — each card starts as one small row and its arrow (PC1.8.12 / 1.5.13) opens it for that visit. Kept in `card-prefs.json`.
- **💊 Supplements** (PC1.17.1): **Your choices** (zinc every day, the magnesium tablets, the 4,000 IU softgel days, the beef organ capsules — they were under the card's "More"), **Added by you** with a **Remove** for each (press twice) and **Add a vitamin or supplement** (PC1.17.5; the window the old + opened).
- **🧴 Skin care** (PC1.17.2): your products — **Remove** / **Put back** for the five the plan knows, and the ones you added with a form to add one. (Skin-care *routines* are made by Mimi from your products: take a product off and the plan changes. Adding a routine of your own isn't built.)

**Less text on the Supplements card.** Gone from the card: the "Zinc: next …" and "Vitamin D3 4,000 IU: next …" lines under the list, the red **⛔ Over the limit** line, and the **More** button with the safety check and the long NHS notes. The safety check (this day's amounts against the NHS limits, with the zinc average) is now in the **Vitality card's More information** (PC1.15.16.97), and a small red **⛔ n over a limit** appears on its header when a day's supplements go over one. The per-supplement notes are still under each **!**.

**Points everywhere.** The **skin care** evening shows its **+30** (its share of the day's 100) beside its tick (PC1.5.14.n; not on a rest night), and every **habit** shows what it is worth **under its emoji** in the Journal card (**+10**, a red **−15** for a bad habit, **0** if not scored; the ⚙ on the Vitality card sets them).

**The phone** has the same: the ⚙ on both cards (0.23.6, 0.24.11) opening the settings window 0.34 (display choice, supplement choices, skin products Remove/Put back — kept on the phone — and the products you added, which are in the care record both apps share), the +30 on each evening (0.23.7), the points under each habit in the Log Habit panel, the safety check in the Vitality card's More information (0.33.16.97), and the Calendar page in the desktop's order: Tasks, Vitality, Habits, Supplements, Skin care. **Not on the phone yet:** adding your own supplements (Wellman, the clove, garlic and cayenne rows, the "!" notes, the "taken with" lines) — those are desktop-only.

## Start with Windows (top bar, 2026-11-26)

The **Start with Windows** switch (PC0.7) sits in the top bar just left of the Reference mode switch. **It is on until you switch it off**: Mimi then **opens by itself when you sign in to Windows**.
Switching it on puts `"…\Mimi\Mimi.exe"` in Windows' own per-user start list (the registry's `Run` key — the list **Task Manager → Startup apps** shows, where it can also be switched off) under the name
**Mimi**; switching it off takes just that entry out. Nothing else in the list is ever touched. The choice is kept in `%APPDATA%\a2-desktop\startup.json`, and **every time Mimi starts it makes Windows'
list match the choice again** — so the entry follows the program if it is ever installed somewhere else, and comes back if something removed it. It only works for the **installed** program (the
`Mimi.exe` the Start menu and Desktop shortcuts open): a copy run from a build, or the demo, leaves the switch greyed out and never touches Windows' list. Code: `data/StartupLaunch.kt`.

## The window frame
The window has no Windows title bar: the app draws its own, near-black, with the minimise,
maximise/restore and close buttons in red (close turns solid red when hovered). Because Windows no
longer provides the frame, the app does what it did: drag the bar to move, double-click it to
maximise/restore, drag any edge or corner to resize (it won't go below 1060 × 700), and maximising
fills the screen above the taskbar without covering it. Maximise is done by remembering the window's
bounds and filling the usable area, not through Windows' maximised state, which restores an
undecorated window badly. `TitleBarTest` covers the buttons, colours and resize maths; drag, resize,
maximise/restore, minimise and close were also driven on the real window with the mouse.

**The size it opens at.** Every launch opens the window at **1360 × 860** (`WINDOW_WIDTH_DP` and `WINDOW_HEIGHT_DP` in `Main.kt`): the
size you resize or maximise it to is not remembered, and nothing on a page changes it. At that size the Calendar's left column (the
Supplements and Skin care cards, `LEFT_COLUMN_DP`) is **300** wide — it was 360; 300 is the narrowest that lets every row break only
between words ("Niacinamide" splits in the middle at 280) — which leaves the month grid about 74 wide for each day (it was 65).
`WindowSizeTest` pins both.
