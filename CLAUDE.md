# NamePair

Kotlin/Compose Android app. See README.md for what it does and where the code is.

- Put rules in `data/NameLogic.kt` (no Android imports) and test them in `NameLogicTest`.
- Give every field in `data/Models.kt` a default value, or older saves stop loading.
- Never change `app/debug.keystore` or `applicationId`: installed copies could no longer update.
- The in-app updater reads `versionCode: N` from the `latest` release notes written by `.github/workflows/build-apk.yml`. Change both together.
- Never send Firestore an empty map in a merge: it wipes the saved one.
- The deck order must be the same on both phones. Don't use randomness or per-phone data in `NameLogic.deck`, apart from hiding names already swiped.
- `firestore.rules` is pasted into the Firebase console by hand. If you change it, say so.
- Boy names only for now.
- Pushing to `main` ships an update to both phones. A build passing isn't proof it works on a phone.
