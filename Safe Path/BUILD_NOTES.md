# Build and Scope Notes

## Included

- Kotlin + XML Material Components Android project
- MVVM + Repository structure
- Demo citizen and demo authority modes without service credentials
- Firebase Auth and Firestore cloud implementations
- Supabase-compatible image upload through Retrofit
- MapLibre map using OpenStreetMap raster tiles
- Fused Location Provider, CameraX, Glide, FCM receiver
- Mandatory Gemini analysis before report submission
- Community confirmation, report status flow, authority dashboard, and prototype SOS
- Firestore rules, indexes, Supabase policy SQL, Bangla setup guide, technical write-up, and demo script

## Important scope limits

- The SOS flow is a competition prototype and is not connected to police, fire, medical, or government emergency services.
- Automatic server-side FCM sending is not included because privileged server credentials must not be embedded in an Android app. Incoming FCM works, and Firebase Console test messages can be used.
- Without Supabase configuration, cloud reports store a local image URI; use Supabase for a multi-device image demo.
- Demo-mode reports are in memory and reset when the app process restarts.
- OpenStreetMap public tiles are suitable only for low-volume prototyping under their usage policy.

## Validation performed in the generation environment

- Project file structure checked.
- All Android XML files parsed successfully.
- Resource ID references checked for missing project resources.
- Gradle bootstrap JAR and wrapper properties included.

A full Android Gradle build was not executed in the generation environment because it has no Android SDK and no external network access for Gradle/Maven dependencies. Android Studio must perform the first Gradle sync on a connected computer.
