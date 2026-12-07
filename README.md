# Crafterdroid

Android client for [CrafterBin](https://github.com/parenworks/crafterbin), a temporary file
sharing service written in Common Lisp.

Upload photos, files, and text to a CrafterBin server from your phone, then share the links
anywhere.

## Features

- Share sheet target: share images, files, and text from any app straight to CrafterBin
- In-app photo picker, file picker, and camera capture
- Paste text and upload it as a file
- Fetch and store a remote URL
- Secret URLs (longer, harder to guess)
- Custom expiry in hours
- Upload history with management tokens: copy links, open, share, delete, and extend expiry
- Configurable server base URL (defaults to crafterbin.glennstack.dev)

## Build

Requires JDK 17 or newer and an Android SDK with platform 35.

```bash
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

Point `local.properties` at your SDK if needed:

```
sdk.dir=/path/to/android/sdk
```

CI builds a release APK on every push. Grab it from the Actions artifacts.

## License

MIT
