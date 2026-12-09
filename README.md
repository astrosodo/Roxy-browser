# Roxy Browser / روكسي للمتصفح

متصفح أندرويد خاص وسريع وقابل للتخصيص بالكامل، مبني على **GeckoView** (محرك فايرفوكس) — بدون telemtry، بدون حسابات، وبدون خدمات Google داخل التطبيق.

A private, fast, deeply customizable Android browser built on **GeckoView** (the Firefox engine) — no telemetry, no accounts, no Google services.

## Features / المميزات

- 🔒 Enhanced tracking protection + third-party cookie blocking + HTTPS-only mode.
- 🔍 Search engine button to switch instantly between **DuckDuckGo**, **Brave**, **Startpage**, **Google**, **Bing**, and a custom template.
- 🧩 Add-ons manager: import Firefox **WebExtension** files (`.xpi` / `.zip`) and enable/disable them.
- 🗂 Multiple tabs, private tabs, history, bookmarks, and clear-on-exit.
- 🎨 Full customization panel: accent color, dark mode, tab bar visibility, toolbar position, text size, homepage, and language (العربية / English with RTL).
- ⬇️ Downloads, share, and a distinctive Roxy crystal icon (not a fox, not a clone of any other browser).

### Important note about add-ons / ملاحظة مهمة عن الإضافات

GeckoView runs **Firefox WebExtensions** only. Chrome/Chromium extensions (`MV3`, `chrome.*` APIs) are **not compatible** and cannot be supported by this engine. Files imported from disk must be Mozilla-signed Firefox add-ons (`INSTALLATION_METHOD_FROM_FILE` still validates the signature). A built-in unsigned add-on (`Roxy Shield`) is bundled in `assets/` via `installBuiltIn`.

> محرك Gecko لا يشغّل إضافات كروم. الإضافات المدعومة هي WebExtension الخاصة بفايرفوكس، والملفات المستوردة من الجهاز يجب أن تكون موقّعة من Mozilla. توجد إضافة مدمجة خفيفة (Roxy Shield) لتجربة النظام.

## Build / البناء

The GitHub Actions workflow builds and signs the APK with the same release keystore pattern used by `Sodo-file-manager`, then publishes it as a GitHub Release.

```bash
gradle assembleRelease --no-daemon
```

Required secrets (same as Sodo project): `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`.

## License

Personal project.
