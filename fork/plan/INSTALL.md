# Installing Loop for iOS on your iPhone (free Apple ID)

You need your Mac **once** (and again only if SideStore's pairing breaks, e.g. sometimes after an iOS update).
After that, everything happens on the iPhone. Takes about 20 minutes.

> Important: **never delete the Loop app** to "fix" it. Deleting erases your habits. If it stops opening,
> it has only expired — refresh it in SideStore (step 4) and everything comes back.

## What you need
- Your iPhone (iOS 17 or newer), your Mac, and a USB cable.
- An Apple ID with two-factor login. It can be your normal one; Apple only uses it to sign the apps.
  It never goes to us or to GitHub.
- SideStore source (ios-v0.0.1): `https://nitzan83.github.io/uhabits/sidestore/source.json`
- GitHub release: `https://github.com/nitzan83/uhabits/releases/tag/ios-v0.0.1`
- IPA (also attached to that release): `https://nitzan83.github.io/uhabits/sidestore/LoopHabits.ipa`

ios-v0.0.1 is the shell. The first screen says **Loop core OK — 0 habits**.
Import, reminders, and widgets are not in this build. T09 is installing this shell.
The on-device probe (diagnostics and one widget) is branch `task/t10-device-probe` and is not released.

## 1. On the iPhone: install LocalDevVPN
1. Open the App Store, search **LocalDevVPN**, install it. (It's a local-only "VPN" that lets SideStore talk to
   your own phone. No traffic leaves the phone.)
2. Open it once and allow the VPN configuration.

## 2. On the Mac (the only time): install SideStore with iloader
1. Download **iloader** for macOS from https://github.com/nab138/iloader/releases (the .dmg) and open it.
   If macOS warns it's from the internet, right-click → Open.
2. Plug the iPhone into the Mac. On the phone tap **Trust** and enter your passcode.
3. In iloader: sign in with your Apple ID (case-sensitive) → select your iPhone → **Install SideStore (Stable)**.
4. Wait for "success". You can unplug and put the Mac away.

(Alternatives: Sideloadly or AltServer also work for the first install, but Sideloadly does not set up the
"App Group" that widgets need, so prefer iloader + SideStore.)

## 3. On the iPhone: finish SideStore setup
1. Settings → General → **VPN & Device Management** → under "Developer App" tap your Apple ID → **Trust**
   (on iOS 18+: "Allow & Restart", then enter passcode).
2. Settings → Privacy & Security → scroll down → **Developer Mode** → On. The phone restarts; confirm "Turn On".
3. Open **LocalDevVPN** → **Connect**.
4. Open **SideStore** → sign in with the same Apple ID → **My Apps** → tap the **7 DAYS** button next to
   SideStore. If asked to revoke/create a certificate, tap **Yes / Refresh Now**. SideStore closes and reopens.

## 4. Install Loop
1. In SideStore → **Sources** → **+** → paste the Loop source link above → **Add**.
2. Open the Loop source → **Loop Habits (iOS port)** → **Get/Install**. Keep LocalDevVPN connected.
3. Loop appears on the home screen. Open it.
4. First screen: tap **Import Android backup** if you have one (see below), or **Start fresh**.
5. Allow notifications when asked (for reminders).

### Bringing your Android Loop data over
On Android (if you still have it): Loop → Settings → **Export full backup** → save the `.db` file to Google Drive
or email it to yourself. On the iPhone: save that file to Files, then in Loop → Settings → **Import** → pick it.
(If you only have an old automatic backup file from Android, that works too.)

### Adding widgets (if this version has them)
Long-press the home screen → **+** → search **Loop** → pick a widget. If it says "Open Loop to finish setup",
open Loop once. If it still says so, reinstall Loop **through SideStore** (not Sideloadly) and tell us.

## 5. Every week (mostly automatic)
- Apps signed with a free Apple ID expire after 7 days. SideStore renews them in the background **if
  LocalDevVPN is connected and you're on Wi-Fi**. Keep LocalDevVPN on.
- Check once a week: SideStore → My Apps. If a counter shows 1–2 days, tap it to refresh now.
- Loop also shows a banner "Refresh me in SideStore" two days before it expires.
- Only 3 sideloaded apps can be active at once (SideStore counts as one), and only 10 new app IDs per week.

## 6. Updates
SideStore shows an update badge for Loop when a new version is released → **Update**. Your data stays.

## Troubleshooting
| Problem | Fix |
|---|---|
| Loop won't open / "no longer available" | Expired. Connect LocalDevVPN → SideStore → My Apps → tap the days counter on Loop. Don't delete it. |
| SideStore itself expired | Same, tap SideStore's own counter first. If SideStore won't open, you need the Mac: iloader → install SideStore again (your apps and data stay). |
| Refresh fails with a pairing error | Often after an iOS update. Mac: iloader → Manage Pairing File → **Place beside SideStore**. |
| "Maximum number of apps" | Free accounts allow 3 active sideloaded apps. Remove one you don't use from SideStore. |
| "Too many App IDs" | Wait — IDs expire 7 days after they were created. |
| Reminders don't fire | Settings → Notifications → Loop → Allow. Then open Loop once so it reschedules. |

## 10-minute check after each release (please send a screenshot of step 5)
1. Open Loop; your habits are there. 2. Check one habit for today. 3. Wait for (or set a 2-minute) reminder,
tap **Check** on the lock screen. 4. Run the "Check habit" Shortcut. 5. Settings → tap the version 7 times →
screenshot the Diagnostics screen and send it.

Sources: SideStore install guide https://docs.sidestore.io/docs/installation/install ;
limits https://docs.sidestore.io/docs/faq ; App IDs https://faq.altstore.io/altstore-classic/app-ids ;
Sideloadly and App Groups https://github.com/kolbicz/WQFiles/issues/33
