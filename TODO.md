# TODO

Remaining tasks on the Android app. A finished task is removed from this list (the Git
history keeps track of what was done).

- [ ] **App Links** (package `org.carbure.app`): add the SHA-256 fingerprint of the release
      signing key (or of Play App Signing) to `docs/.well-known/assetlinks.json` of the
      Carbure-docs repository; only the debug key is listed today. Then check
      `adb shell pm get-app-links org.carbure.app` (state `verified`) and that a QR code with
      `https://carbure.org/app/?server=<API URL>` opens the app with the server prefilled.
- [ ] **Firebase** (push notifications): create the Firebase project and the Android app
      `org.carbure.app`, store `app/google-services.json` (never committed) in base64 as the
      secret `GOOGLE_SERVICES_JSON_BASE64` (the release fails without it), and give its
      service account to Carbure Push (`fcm_service_account`, checked by `push-admin check`).
