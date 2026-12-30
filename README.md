# NamePair

Android app for two people to pick a baby boy's name. Swipe on your own phones; names you both love are matches.

- Right is love, left is pass, up is maybe. Both phones show the same order, so matches turn up early.
- Star matches, or go head to head to rank them. Both people's picks count.
- Compare both people's swipes side by side, with totals, filters and a CSV export.
- Filter by style, origin, length, first and last letter. Add your own names. Preview middle and last names.
- Works offline and syncs later.

## Database setup (already done)

The project is `namepair-88c36` on Firebase's free plan. These are the steps that made it, in case it ever needs redoing.

1. At https://console.firebase.google.com create a project. Analytics isn't needed.
2. **Authentication > Sign-in method**: turn on **Anonymous**.
3. **Firestore Database**: create a database (production mode), then paste `firestore.rules` into its **Rules** tab and publish.
4. **Project settings > Your apps**: add an Android app with package name `com.namepair.app` and download `google-services.json`.
5. Put that file at `app/google-services.json` in this repo. It identifies the project and isn't a password; the rules protect the data.

## Install and update

GitHub Actions builds every push to `main` and publishes `NamePair.apk` to the
[latest release](https://github.com/bt1002/NamePair/releases/tag/latest). Install it once from there.
After that the app checks for a newer build each time it opens, and **Settings > Check for updates** does it on demand.

The repo must be public for in-app updates, because the app downloads them without a GitHub login. Swipes are never in the repo.
`app/debug.keystore` is committed on purpose: every build needs the same signature to update in place.

## Name data

`app/src/main/assets/names.tsv` is built by `tools/build_names.py` from the Social Security national baby name files
(https://www.ssa.gov/oact/babynames/limits.html), currently through 2020, plus `tools/meanings.txt`. Meanings were written by Claude
without checking a reference. To use newer years, unzip the current `names.zip` and run `python3 tools/build_names.py FOLDER`.

The Caveat Brush font is under the SIL Open Font License (`tools/caveat-brush-LICENSE.txt`).
