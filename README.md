# Galaxy Cleaner

An open-source, privacy-first Android storage review utility written in Kotlin. Designed for Galaxy devices and Android 11+, it helps users inspect files before choosing what to permanently delete. No ads, account, subscription, or Internet permission.

## Features

- Review WhatsApp media, Downloads, and supported public storage folders by file type, age and size.
- Preview supported images, videos, audio, PDFs and text, or open eligible files in an external viewer.
- Review and select files explicitly; no automatic deletion. Known backups, credentials and protected data are excluded from deletion.
- Local processing with no network permission.

## Download

[Galaxy Cleaner 0.2.0 APK](dist/Galaxy-Cleaner-0.2.0.apk) (development build). See the [installation instructions in Portuguese](dist/COMO-INSTALAR.md) and [SHA-256 checksums](dist/SHA256.txt).

**Warning:** Deletion is permanent. Test with disposable files first. The app requests broad Android storage access, but restricts its scanning and deletion logic to supported public folders. This is an independently developed experimental app, not affiliated with Samsung or WhatsApp. Device compatibility and preview behavior still require validation.

## Build and test

Requires Java 17 and Android SDK 35. Open the project in Android Studio or run:

```sh
./gradlew test :app:lintDebug :app:assembleDebug
```

On Windows, use `gradlew.bat` instead. The Android UI is in `app/`, file inventory and deletion rules in `core/`, and design documentation in `docs/`.

## Documentation and contributions

[Documentacao completa em portugues / Full Portuguese documentation](LEIA-ME.md). Issues and pull requests are welcome; please avoid sharing private file names or paths in reports. Particularly useful contributions include device compatibility reports, careful tests for protected-file handling, accessibility fixes, and translations.

## License

[MIT](LICENSE).
