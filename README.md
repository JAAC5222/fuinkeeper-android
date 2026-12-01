# FuinKeeper for Android

Client for the FuinKeeper backend. Sign-in is Google only; the backend decides
which accounts are allowed.

## Translation

Comments and category names are translated on the device. Google Translate
powers translation within this application
([Cloud Translation](https://cloud.google.com/translate)). Any store listing or
help page for the app must say the same and include that link.

## Setup

1. Deploy the backend and note its HTTPS URL.
2. In the same Google Cloud project as the backend's web client ID, create an
   OAuth client ID of type **Android** with package name `com.example.finance`
   and the SHA-1 of your signing key (`./gradlew signingReport`). Create one
   per signing key (debug and release).
3. Add the lines from `local.properties.example` to `local.properties`.
4. Build with Android Studio, or `./gradlew assembleDebug`.

Each person must sign in once before being invited to a shared group. The app
does not create groups or send invitations by itself.
