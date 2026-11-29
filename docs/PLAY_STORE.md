# BD সাথী — Google Play submission kit

Everything needed to publish BD Sathi on Google Play, ready to copy into the Play Console.
Upload file: `BD-Sathi-<version>-play.aab` from the GitHub release (never the APK; the APK is the self-updating test build).

---

## 1. Store listing

**App name** (30 max): `BD সাথী - ওষুধ মনে করানো`

**Short description**
- বাংলা (80 max): `ওষুধ খাওয়ার সময় বাংলায় কথা বলে মনে করায়। পরিবারের সবার জন্য, ইন্টারনেট ছাড়াই।`
- English (80 max): `Medicine reminders spoken aloud in Bangla, for the whole family. Works offline.`

**Full description — বাংলা**

```
BD সাথী আপনার প্রতিদিনের সাথী। প্রথম অংশ "ওষুধ": আব্বু-আম্মু, দাদা-দাদি বা নিজের ওষুধ খাওয়ার সময় হলে ফোন বাংলায় কথা বলে মনে করিয়ে দেয়।

• সময় হলে এলার্ম বাজে, স্ক্রিন জ্বলে ওঠে, লক স্ক্রিনেও ওষুধের ছবিসহ বড় পেজ খোলে
• "খেয়েছি", "১০ মিনিট পরে" আর "বাদ দিন" বড় বাটন
• সাড়া না দিলে বারবার মনে করায়
• নিজের কণ্ঠে রেকর্ড করুন: "আব্বু, ওষুধ খাওয়ার সময় হয়েছে"
• ওষুধের পাতার ছবি তুললে নাম নিজেই বসে যায়
• প্রতিদিন, একদিন পর পর বা সপ্তাহের নির্দিষ্ট দিনে; প্রতি বেলায় আলাদা মাত্রা
• দরকার হলে খাওয়ার ওষুধ (ব্যথা, জ্বর) এক চাপে লিখে রাখুন
• ওষুধ শেষ হওয়ার আগেই "কিনতে হবে" জানায়
• গত ৭ দিনের হিসাব, ডাক্তারকে দেখানোর জন্য ৩০ দিনের PDF
• পরিবারের কয়েকজন এক ফোনে
• হোম স্ক্রিন উইজেট, সাদা থিম, বড় লেখা, PIN লক
• ব্যাকআপ ফাইল: ফোন বদলালেও সব ফেরত

আপনার কোনো তথ্য কোথাও যায় না: কোনো অ্যাকাউন্ট নেই, বিজ্ঞাপন নেই, ইন্টারনেট লাগে না।

BD সাথী শুধু মনে করিয়ে দেয়, চিকিৎসার পরামর্শ দেয় না। ওষুধ ও মাত্রা ডাক্তারের কথামতো খাবেন।
```

**Full description — English**

```
BD Sathi is your everyday helper. Its first part, "Medicine", reminds you or your parents and grandparents to take each medicine, out loud in Bangla.

• At the time, the alarm rings, the screen turns on and a big page with the medicine photo opens, even on the lock screen
• Big "Taken", "In 10 minutes" and "Skip" buttons
• Rings again if nobody answers
• Record your own voice: "Dad, it's time for your medicine"
• Take a photo of the strip and the name fills in by itself
• Every day, every other day or chosen weekdays; a different amount at each time
• "When needed" medicines (pain, fever) in one tap
• Warns before a medicine runs out
• The last 7 days at a glance, and a 30-day PDF for the doctor
• Several family members on one phone
• Home screen widget, light theme, bigger text, PIN lock
• Backup file: everything comes back on a new phone

None of your data leaves the phone: no account, no ads, no internet needed.

BD Sathi only reminds; it does not give medical advice. Take medicines as your doctor says.
```

**Category:** Medical (or Health & Fitness) · **Tags:** medicine reminder, pill reminder, Bangla
**Contact:** the developer email of the Play account · **Website:** https://bdcoderai.onrender.com/products
**Privacy policy URL:** https://github.com/jhfarhanyt20-coder/BD-Sathi/blob/main/PRIVACY.md

**Graphics** (in `docs/play/`):
- App icon 512×512: `play-icon-512.png` (repo root)
- Feature graphic 1024×500: `docs/play/feature-graphic.png`
- Phone screenshots: `docs/play/screen-*.png`

---

## 2. App content forms

**Privacy policy:** the URL above.

**Ads:** No, the app has no ads.

**App access:** All functionality is available without special access (no login).

**Content rating** (IARC questionnaire): category "Reference, News, or Educational" / "Utility". Answer **No** to violence, sexual content, language, controlled substances (the app only reminds to take prescribed medicine; it does not promote drug use), gambling, user interaction, sharing location, purchases. Expected rating: Everyone / 3+.

**Target audience:** 18 and over (and older people). Not designed for children. Not in the Families program.

**News app:** No.

**Health apps declaration:** The app is a **medication reminder / adherence** tool. It does not diagnose, treat or give medical advice, is not a medical device, and handles no data from health providers. Select the feature "Medication and treatment management" (wording may differ). No health data leaves the device.

**Data safety:**
- Does the app collect or share any of the required user data types? **No.**
  (Medicine names, photos, voice recordings and dose history are stored only on the device and never transmitted. Google's definition: "collected" = sent off the device. On-device processing (ML Kit text recognition) does not count.)
- Is all user data encrypted in transit? Not applicable (no data is transmitted).
- Can users request that data be deleted? Yes: uninstall or Clear data; people and medicines can be deleted in the app.

**Government apps:** No. **Financial features:** No.

---

## 3. Permission declarations

| Permission | Declaration needed | What to write |
|---|---|---|
| `USE_FULL_SCREEN_INTENT` | **Yes** (Android 14+) | Core function is an alarm: a medicine reminder must open a full-screen alarm page over the lock screen at the scheduled time, so an older person sees the medicine photo and can tap "Taken". |
| `SCHEDULE_EXACT_ALARM` | No form (user grants it) | — |
| `FOREGROUND_SERVICE` (type `shortService`) | No form for shortService | Used for at most ~2 minutes while the reminder rings and is spoken. |
| `RECORD_AUDIO` | No form | Only when the user taps Record to save a voice message. |
| `RECEIVE_BOOT_COMPLETED` | No | Sets reminders again after a restart. |
| `REQUEST_INSTALL_PACKAGES` | — | **Not in the Play build** (only in the GitHub test build). Keep it that way. |

---

## 4. Testing before production (new personal developer accounts)

Google requires a **closed test with at least 12 testers for 14 days in a row** before you can apply for production.

1. Play Console > Testing > Closed testing > create a track, upload the `-play.aab`.
2. Add 12+ testers by Gmail address (friends and family) or a Google Group.
3. Testers open the opt-in link, install from Play and keep it installed for 14 days, opening it now and then.
4. After 14 days: Dashboard > "Apply for production" and answer the questions (who tested, what you learned, what you changed).

---

## 5. Before every Play upload

- Version goes up one patch: tag `v0.1.x` → the build makes `BD-Sathi-0.1.x-play.aab`.
- Use **Play App Signing** (Google keeps the app key; our key in `VibeCoderAI-secrets\bd-sathi` is the upload key — never lose it, a backup zip exists).
- Test the alarm on at least one Xiaomi/Redmi, one Samsung and one other phone, and on Android 8 and 14+.
