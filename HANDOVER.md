# B2B App — Handover for a new chat

Give this whole file to any new Claude chat and say: "Read this, open my GitHub repo and continue. Talk to me in Urdu."

## Owner
- Abdul Quddus (Abdulquddus Muhammad Rafiq), Business Development Manager – Pakistan, Al Sheikh Reservation (Madinah).
- Works only from his phone (no PC). Tell him before big changes. Reply in Urdu script.
- Messages for travel agents: in Urdu, Roman Urdu and English.

## Accounts
- GitHub user: Abdul0952
- Repo: Abdul0952/My-app, branch main
- Google Cloud project: video-call-app-516700 (OAuth in Testing mode)
- Web client ID: 32727657037-jomr64a2e7r4299rgpectkn7n7a6ufj9.apps.googleusercontent.com
- Only his 2 Gmail accounts can sign in (stored as SHA-256 hashes in MainActivity.java, constant ALLOWED).

## The app
- Name: B2B (was "AQ Plan", before that "Q Call"). Package com.abdul.videocall kept so updates install over the old app.
- Purpose: business contact lists. First business: Pakistani travel/Umrah agents, to sell hotels, Umrah visa and transport for Al Sheikh Reservation.
- Latest version at time of writing: v1.34 (21 Dec 2026).

## How building works
- Push files with the GitHub connector. Long text files (2,000+ chars, max 64 KB per call) can be sent as file refs "sha256:<hash>:<absolute path>"; short files and base64 must be written inline.
- GitHub Actions builds the APK on every push and publishes release v1.N. Commits with "[skip ci]" don't build.
- The connector cannot change .github/workflows/build.yml (403), so the release is still named "Video Call" and the file VideoCall.apk. That's fine.
- Do not put email addresses in pushed files (a privacy check blocks it).
- The connector cannot send binary files. The app icon is stored as base64 text in app/icon/ic_b2b.b64 (144x144 PNG); app/build.gradle decodes it to a PNG at build time (drawable ic_b2b, used in AndroidManifest.xml).

## Files
- app/src/main/java/com/abdul/videocall/MainActivity.java — WebView; crash reporter dialog; Google sign-in (Credential Manager); in-app update from the GitHub latest release with a required "Update required" screen; tel:/wa.me/mailto/https links open in phone apps.
  JS bridge "Android": profile, setName, googleSignIn, signOut, allowed, version, checkUpdate, installUpdate, asset(path), open(url), saveFile(name,text,mime), pickFile() -> window.onFile(name,text), share, copy, toast.
- app/src/main/assets/index.html — screens + "Royal Glass" purple CSS.
- app/src/main/assets/app.js — all logic.
- app/src/main/assets/data/travel1-11.tsv — travel agents (app.js loads travel1 … travel40, stops at the first missing file; keep each file under 60 KB so the connector can push it). Columns: id (B01-01 … groups of 20), n name, s short name, c city, p phone (+92…), e email, t (L = landline), u (1 = Umrah), w website, rt rating, rv reviews, m Google place_id or a full Google Maps URL.
  travel1-4: 1,971 agents (B01–B99). travel5: 115 Punjab agents — Chiniot, Jhang, Shorkot (B100–B105). travel6-11: 2,830 more Punjab agents from Google Maps (B106-01 – B247-10), added 23 Dec 2026; city = nearest town to the Google location (includes some Multan/Faisalabad/Lahore etc.). Still to scrape in Punjab: Sarai Alamgir, Pind Dadan Khan, Chakwal, Talagang, Attock, Taxila, Gujar Khan, Pindi Gheb, Nankana Sahib, Shahkot, Muridke, Ferozewala, Pattoki, Chunian, Kot Radha Kishan, Depalpur, Rajanpur, Jampur, Taunsa; then Sindh. Next code: B247-11.
- Source sheets in his Google Drive folder "Pakistan Travel Agents - Hotel Business" (e.g. "Pakistan Travel Agents by City", "Travel Agents - Punjab - Chiniot, Jhang, Shorkot (B100-B105)").

## Features now
- Home: businesses with progress; Add business (empty or import CSV — Name/Phone/City/Email auto-detected).
- Business screen: stats (Total/Called/WhatsApp/OK/Left), search, filters: To do (default, hides OK), All, Not contacted, Called, WhatsApp, Not OK, OK, Follow-up, Interested no group, Group made, Umrah, city, group.
- Each row: Call and WhatsApp buttons; tapping auto-ticks with date. First WhatsApp message = Urdu + English with the agency name, 5 bodies rotating.
- Contact sheet: tap or pull down the top bar to close; buttons for Email / Website / Maps (only those the agent has); ticks Called / WhatsApp sent / WhatsApp group made; Response (Interested, Not interested, Call back, No answer, Booked); comment; next follow-up date; "OK — clear" marks done and opens the next not-OK agent.
- Ready messages: language buttons اردو / Roman / English (choice remembered as "mlang"); messages: First message, Group invite, Ask for rate details, About Al Sheikh Reservation (agency name filled in). Each has Full (show whole text), Copy and WhatsApp. Texts are in the READY list in app.js.
- Menu: add contact, import more CSV (skips same phone), export CSV, edit WhatsApp message ({name}), rename, clear ticks, delete business.
- Settings: change name, Backup/Restore (JSON file), check update, sign out.
- Data is only on the phone (localStorage): biz, rows_<id>, st_<id> = {rowId:{c,w,g,ok,r,cm,f}}, mlang. Backup files keep app: 'AQ Plan' inside so old backups still restore.

## Not wanted yet
- Commission/booking records.

## Next (planned, not done)
- Auto backup to Google Drive (he asked for it). Plan: Settings button to allow Drive access once (scope drive.file), file "AQ-Plan-backup.json" in a Drive folder, auto update about 10 s after each change and when the app closes, "Back up now" and "Restore from Drive" buttons. He must first enable Google Drive API at console.cloud.google.com for project video-call-app-516700.

## Other ideas
- Today's follow-up list + notifications, daily WhatsApp target, history of every call/comment, edit agent details, same data on both accounts (online database), sorting, PIN lock, Urdu screens.
