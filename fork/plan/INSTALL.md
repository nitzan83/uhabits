# Installing Loop for iOS on your iPhone (free Apple ID)

You need your Mac **once** (and again only if SideStore's pairing breaks, e.g. sometimes after an iOS update).
After that, everything happens on the iPhone. Takes about 20 minutes.

> Important: **never delete the Loop app** to "fix" it. Deleting erases your habits. If it stops opening,
> it has only expired — refresh it in SideStore (the weekly step below) and everything comes back.

## What you need
- Your iPhone (iOS 17 or newer), your Mac, and a USB cable.
- An Apple ID with two-factor login. It can be your normal one; Apple only uses it to sign the apps.
  It never goes to us or to GitHub.
- SideStore source (paste this in SideStore): `https://nitzan83.github.io/uhabits/sidestore/source.json`
- GitHub release, with the IPA attached: `https://github.com/nitzan83/uhabits/releases/tag/ios-v0.0.1`

This build is the first installable shell (ios-v0.0.1). Open the app and you should see
**Loop core OK — 0 habits**. There is no habit list, import, reminders, or widgets yet.
If SideStore says it cannot add the source, the website is not published yet. That is a
one-time GitHub Pages switch on the computer, not something to fix on the phone.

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

## 4. Add the Loop source and install it
1. In SideStore → **Sources** → **+** → paste this link → **Add**:
   `https://nitzan83.github.io/uhabits/sidestore/source.json`
2. Open that source → **Loop Habits (iOS port)** → **Get** (or **Install**). Keep LocalDevVPN connected.
3. Loop appears on the home screen. Open it.
4. The screen should say **Loop core OK — 0 habits**. That is the whole app in this version.
   Send a screenshot of that screen.

## 5. Every week (mostly automatic)
- Apps signed with a free Apple ID expire after 7 days. SideStore renews them in the background **if
  LocalDevVPN is connected and you're on Wi-Fi**. Keep LocalDevVPN on.
- Check once a week: SideStore → My Apps. If a counter shows 1–2 days, tap it to refresh now.
- This shell does not show its own expiry banner. The counter in SideStore is the one to watch.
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
| SideStore cannot add the source | The source website is not up yet. Wait until `source.json` opens in Safari, then try Add again. Do not delete SideStore. |

## Check after this install
1. Open Loop.
2. The screen says **Loop core OK — 0 habits**.
3. Send a screenshot of that screen.

Habits, reminders, Shortcuts, and a Diagnostics screen are not in ios-v0.0.1. Those checks come with a later build.

Sources: SideStore install guide https://docs.sidestore.io/docs/installation/install ;
limits https://docs.sidestore.io/docs/faq ; App IDs https://faq.altstore.io/altstore-classic/app-ids ;
Sideloadly and App Groups https://github.com/kolbicz/WQFiles/issues/33
