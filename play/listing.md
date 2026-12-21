# Google Play store listing (draft)

Copy these into Play Console › Grow users › Store presence › Main store listing.

## App name (30 characters max)

two-sec: Pause before you scroll

## Short description (80 characters max)

A breathing pause before the apps you choose, so you open them on purpose.

## Full description (4000 characters max)

Ever opened an app without meaning to? two-sec puts a short, calm pause in front of the
apps you choose.

When you open a guarded app, two-sec shows a breathing screen first. A circle grows and
shrinks while you breathe in and out for a few seconds. You see how many times you've
reached for that app today. Then you decide: skip it, or go in.

That small gap is often enough to break the habit loop.

WHAT YOU CAN DO
• Choose which apps to guard, with a quick search.
• Set how long the pause lasts, from 2 to 30 seconds.
• Choose how long an app stays open after you decide to continue, so you aren't paused
  again a minute later.
• Write your own pause message.
• See how often each app was paused, and how often you went in or skipped it, for today,
  the last 7 days or all time.
• Build a good habit: pick an app you want to use more, like a meditation app, and see the
  days you spent at least 5 minutes in it, with a streak.
• Take a break from guarding with one switch.

PRIVATE BY DESIGN
• No account, no ads, no analytics.
• Everything stays on your phone. two-sec doesn't use the internet.
• Free and open source: github.com/srivallabh/two-sec

ACCESSIBILITY SERVICE
two-sec uses Android's Accessibility Service API only to notice which app comes to the
front, so it can show the pause when you open an app you chose to guard. It does not read
anything on your screen, does not see what you type, and collects no data. The app explains
this and asks for your agreement before you turn the service on, and you can turn it off at
any time in Android's settings.

## Category and tags

- App category: Productivity (Health & Fitness also fits)
- Tags: digital wellbeing, focus, habit, screen time

## Contact details

- Email: required by Play and shown publicly. Consider a separate address for the app.
- Website: https://srivallabh.github.io/two-sec/
- Privacy policy: https://srivallabh.github.io/two-sec/privacy/

## Graphics

| Asset | Requirement | File |
| --- | --- | --- |
| App icon | 512 × 512 PNG, 32-bit | `play/graphics/icon-512.png` |
| Feature graphic | 1024 × 500 PNG or JPEG | `play/graphics/feature-graphic-1024x500.png` |
| Phone screenshots | 2 to 8, 16:9 or 9:16, 320 to 3840 px per side | Take on your phone (see below) |

Suggested screenshots, in order:

1. The pause screen with the breathing circle (open a guarded app).
2. The pause screen after the countdown, showing "Open" and "I'll skip it".
3. The home screen with a few guarded apps and today's counts.
4. The app picker with search.
5. Settings (pause length, stay-open time, message).

---

# Policy forms (Play Console › Policy › App content)

## Accessibility API declaration

Choose: the app is **not** an accessibility tool (do not tick "IsAccessibilityTool").

Core functionality description (paste):

> two-sec helps people reduce impulsive phone use. The user picks apps to guard. When the
> user opens a guarded app, two-sec shows a short breathing pause screen before the app
> opens, and the user chooses to continue or go back. The AccessibilityService listens only
> for TYPE_WINDOW_STATE_CHANGED events and reads only the package name of the app that comes
> to the foreground, to detect when a guarded app is opened, and to time how long apps the
> user picked as habits (such as a meditation app) stay in the foreground. canRetrieveWindowContent is
> false: it does not read screen content, text or user input, and performs no actions. No
> data leaves the device; the app has no internet permission. Android offers no other API
> that lets an app react the moment another app is opened, which is the app's core feature.

Video: record a screen capture (upload to YouTube as unlisted, paste the link) that shows:

1. Fresh install, open two-sec, tap **Turn on**.
2. The in-app disclosure screen, scrolled through, then **Agree and continue**.
3. Android's Accessibility settings, turning on "two-sec app pause".
4. Choosing an app to guard, then opening it and seeing the pause screen.

## Data safety

- Does your app collect or share any of the required user data types? **No.**
  (Foreground app names and counts are processed only on the device and never transmitted,
  which Play does not count as collection.)
- Is all data encrypted in transit? Not applicable (no data transmitted).
- Can users request that data is deleted? Users can clear it by uninstalling the app or
  clearing its storage; there is no data on any server.

## Other declarations

- Ads: **No ads.**
- App access: **All functionality is available without special access** (no login).
- Content rating questionnaire: category "Utility, Productivity, Communication, or Other";
  answer No to violence, sexuality, language, controlled substances, gambling, user
  interaction/sharing, location sharing and purchases. Expected rating: Everyone / PEGI 3.
- Target audience: 18 and over (or 13+). Avoid ticking under-13 ages, which brings the
  Families policy into scope.
- News app: No. Government app: No. Health app: No (it is a habit tool, not a medical app);
  if asked about health features, choose none.
- Financial features: None.
