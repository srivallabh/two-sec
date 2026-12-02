# Publishing two-sec on Google Play

The code side is done in this repository: a separate Play build without self-update, the
accessibility disclosure, target API 36, R8, an App Bundle workflow, a privacy policy and
listing drafts. What's left needs you, because it involves your Google account, identity,
payment or legal declarations.

## 1. Create a Play Console developer account (once)

1. Go to <https://play.google.com/console/signup> and sign in with the Google account that
   should own the app.
2. Choose **Personal** (or **Organization** if you have a registered business with a
   D-U-N-S number; organization accounts skip the testing requirement in step 6).
3. Pay the one-time US$25 registration fee.
4. Complete identity verification (government ID, and for personal accounts a verified
   phone number and email). This can take a few days.
5. Verify that you have access to a real Android device using the Play Console app, if asked.

## 2. Make an upload key (once, keep it safe)

On your computer, with a JDK installed:

```sh
keytool -genkeypair -v -keystore upload-keystore.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Back up `upload-keystore.jks` and its passwords somewhere safe (a password manager). Never
commit it. If you lose it, Google can reset the upload key, but it takes time.

Then add it to GitHub so Actions can sign the bundle: repository **Settings › Secrets and
variables › Actions › New repository secret**:

| Secret | Value |
| --- | --- |
| `UPLOAD_KEYSTORE_BASE64` | output of `base64 -w0 upload-keystore.jks` (macOS: `base64 -i upload-keystore.jks`) |
| `UPLOAD_STORE_PASSWORD` | the keystore password |
| `UPLOAD_KEY_ALIAS` | `upload` |
| `UPLOAD_KEY_PASSWORD` | the key password |

Or sign locally: copy `keystore.properties.example` to `keystore.properties`, fill it in and
run `./gradlew bundlePlayRelease`.

## 3. Publish the privacy policy

The policy is in `docs/privacy/index.md`. Turn on GitHub Pages: repository **Settings ›
Pages › Build and deployment › Deploy from a branch › `main` / `/docs`**. After a minute it
is live at <https://srivallabh.github.io/two-sec/privacy/>, which is the URL the app and the
listing use.

## 4. Create the app in Play Console

1. **Create app**: name "two-sec", default language, App, Free.
2. Package name is `app.twosec`. It is fixed forever once the first bundle is uploaded.
3. Play App Signing is on by default; keep it. Google holds the app signing key and you
   sign uploads with your upload key.

## 5. Fill in App content and the store listing

Use `play/listing.md` for all of these:

- Privacy policy URL
- App access, Ads, Content rating, Target audience, News, Data safety, Government apps,
  Financial features, Health
- **Accessibility API declaration**, including the YouTube video of the disclosure flow
- Main store listing: name, short and full description, icon, feature graphic, and 2 or more
  phone screenshots that you take on your phone

## 6. Closed test (required for new personal accounts)

Personal developer accounts created after November 2023 must run a closed test with at
least **12 testers opted in for at least 14 days in a row** before they can apply for
production access.

1. Build the bundle: **Actions › Play bundle › Run workflow**, then download
   `two-sec-play-aab` from the run page and unzip it.
2. Play Console › Test and release › Testing › **Closed testing** › Create track › create a
   release › upload the `.aab`.
3. Add testers by email list or Google Group, share the opt-in link, and make sure 12 or
   more people opt in **and install** the app.
4. Keep the test running 14 days. Ship small updates during the test if you can; Google
   looks at tester engagement.
5. Then apply for production access (Dashboard), answering the questions about the test.

## 7. Release to production

After access is granted: Production › Create release › upload the bundle (or promote the
closed-test release) › roll out. The first review often takes a few days, longer when an
accessibility declaration is involved.

## Every later update

1. Bump `versionCode` (must increase for every Play upload) and `versionName` in
   `app/build.gradle.kts`.
2. Run **Actions › Play bundle**, upload the `.aab` to a track in Play Console.
3. The sideload build still uses the Release workflow and GitHub Releases as before.

## Notes

- The Play and GitHub builds share the package name `app.twosec` but are signed with
  different keys, so a phone with the sideloaded version must uninstall it before
  installing from Play (settings are lost once).
- On Android 13+, Play-installed apps are not blocked by "restricted settings", so users
  won't need the "Allow restricted settings" step.
- Google may still reject or ask questions about the accessibility use. If it does, the
  reply usually needs the video and the core-functionality text from `play/listing.md`.
