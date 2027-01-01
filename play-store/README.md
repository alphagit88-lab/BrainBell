# Google Play: what goes where

The names of some Play Console menus change from time to time. Read each question before you answer.

## 1. Before you start

- [ ] Replace `CHANGE_DEVELOPER_NAME` and `CHANGE_CONTACT_EMAIL` in both files in `website/`. Use the same developer name as in Play Console.
- [ ] Upload both files to `primelife/public` on the server, then open:
  - https://primelife.itexphere.com/privacy.html
  - https://primelife.itexphere.com/delete-account.html
- [ ] Add a privacy policy link inside the app (Google asks for this too), then build a new AAB.
- [ ] Add real puzzles and events in the admin website. Reviewers open the live app.
- [ ] Create a normal account in the app for Google's reviewers. Never give them the admin login.

## 2. Create the app

| Question | Answer |
|---|---|
| App name | `text/app-name.txt` |
| Default language | English |
| App or game | App |
| Free or paid | Free (a free app cannot become paid later) |

## 3. Store listing

| Field | File |
|---|---|
| Short description | `text/short-description.txt` |
| Full description | `text/full-description.txt` |
| App icon | `graphics/icon-512.png` |
| Feature graphic | `graphics/feature-1024x500.png` |
| Phone screenshots | everything in `screenshots/phone`, in number order |
| 7-inch and 10-inch tablet screenshots | everything in `screenshots/tablet`, for both |
| Category | Lifestyle |
| Contact email | your public support email |
| Privacy policy | https://primelife.itexphere.com/privacy.html |

## 4. App content

| Section | Answer |
|---|---|
| Ads | No ads |
| App access | All or some functions are restricted. Give the reviewer account's email and password. |
| Target audience | 13 and over. Do not tick the younger groups unless the client decides to follow the Families rules. |
| Content rating | Answer truthfully: no violence, sex, drugs, gambling or bad language. Users cannot talk to each other or share their location. |
| News app / Government app / Financial features | No |
| Advertising ID | No, the app does not use it |
| Health apps | Do not choose "no health features". Choose the options closest to medicine reminders and mood check-in. It is not a medical device. |

## 5. Data safety

| Question | Answer |
|---|---|
| Does the app collect or share user data? | Yes, it collects |
| Is all data encrypted in transit? | Yes |
| Can users create an account? | Yes: email and password, and Google sign-in |
| Can users ask for deletion? | Yes: https://primelife.itexphere.com/delete-account.html |

Choose these types. For each one: **Collected**, not shared, not temporary, and **required**, except where noted.

| Data type | What it is | Purpose |
|---|---|---|
| Name | Account name | App functionality, Account management |
| Email address | Login | App functionality, Account management |
| User IDs | Account ID and Google account ID | App functionality, Account management |
| App interactions | Puzzle answers and "Interested" events (Interested is optional) | App functionality, Analytics |
| Device or other IDs | Firebase installation ID | App functionality |

Do **not** choose Health info: reminders and mood stay on the phone and are never sent.

## 6. Upload the app

- [ ] Testing > Closed testing > Create new release. Accept Play App Signing.
- [ ] Upload the signed `.aab` and paste `text/release-notes.txt`.
- [ ] Copy the SHA-1 of the **app signing key** from Play Console. Add it in Google Cloud (project `primelife-club-android`) as a new Android client, package `com.primelifeclub.app`. Without this, Google sign-in fails for everyone who installs from Play.
- [ ] Personal developer accounts made after 13 November 2023 need 12 testers for 14 days in a row before the public release.

Keep a safe copy of your signing key file and its password. Every later upload needs a higher `versionCode`.
