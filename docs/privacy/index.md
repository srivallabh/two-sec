---
title: two-sec privacy policy
---

# two-sec privacy policy

_Effective 12 December 2026_

two-sec is an Android app that shows a short pause before apps you choose to guard. This
policy explains what the app accesses, why, and what happens to that information. In short:
**two-sec does not collect, send or share any personal data.** If you choose, it can keep a
file of your own daily counts in a place you pick, such as your Google Drive.

## Accessibility service

two-sec uses Android's Accessibility Service API (the "two-sec app pause" service). The
app shows an explanation and asks for your agreement before it sends you to Android's
settings to turn the service on, and you can turn it off there at any time.

**What it accesses.** When the app on your screen changes, Android tells the service the
package name of the app that is now in front (for example, `com.example.socialapp`).

**Why.** Only to notice when you open an app you chose to guard, so two-sec can show its
pause screen before that app opens. It is not used for any other purpose.

**What it does not access.** The service is set up so that it cannot read the content of
your screen (`canRetrieveWindowContent` is off). It does not read text, see what you type,
perform actions or taps for you, or collect passwords, messages, contacts or other
personal information.

## Installed apps

To let you choose which apps to guard, two-sec lists the apps on your phone that have a
launcher icon, using Android's package visibility rules. This list is shown only on your
phone and is not stored or sent anywhere.

## Data stored on your phone

two-sec stores these on your phone only, in the app's private storage:

- the apps you chose to guard, and your settings (pause length, unlock time, pause message);
- daily counts of how many times you opened each guarded app and how many times you chose
  to skip it.

This data stays on your phone unless you turn on the daily stats file (below). two-sec has no account, no servers, no ads, no analytics
and no crash reporting. Android's own device backup may include this data if you have
backup turned on; that is handled by Google under your Google account settings, not by
two-sec. Uninstalling two-sec deletes all of it.

## Daily stats file (optional, off by default)

In Settings › Daily stats file you can choose a file, for example in Google Drive. While it is
on, two-sec keeps that file up to date with:

- the apps you guard (package name and app name) and your pause settings;
- for each day, how many times each guarded app was paused and how many times you skipped it;
- your phone's time zone and when the file was last written.

two-sec writes the file through Android's file picker system. It does not upload anything
itself: the app that owns the place you picked (such as the Google Drive app) stores or syncs
the file under that app's own terms and your account with it. You can read, move or delete
the file there at any time. Tap **Stop saving** to turn it off; two-sec then stops writing and
gives up its access to the file, and the file itself stays where it is until you delete it.

## Network

The Google Play version of two-sec does not request internet access.

The version downloaded from GitHub Releases connects to the GitHub API
(`api.github.com`) to check for and download new versions of two-sec. That request
contains no information about you or your apps; GitHub receives the usual technical data
of any web request, such as your IP address, under
[GitHub's privacy statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement).

## Sharing

two-sec does not sell, share or transfer any data to anyone.

## Children

two-sec is not directed at children and does not knowingly collect data from anyone,
including children.

## Changes

If this policy changes, the new version will be posted on this page with a new effective
date.

## Contact

Questions about this policy or the app can be sent by opening an issue at
<https://github.com/srivallabh/two-sec/issues>.
