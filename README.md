# Suitefish Android App

> [!TIP]
> No new features are currently planned for this project. However, users are welcome to create issues or feature requests, which will be reviewed and responded to within 1–3 weeks.

> [!NOTE]
> **Made with AI.** Suitefish is made with the help of artificial intelligence (Claude by Anthropic). See [Made with AI](#-made-with-ai) for what that means for you.

<img src="./_images/_language/de.png" width="25" height="20"> <img src="./_images/_language/en.png" width="25" height="20"> <img src="./_images/_language/es.png" width="25" height="20"> <img src="./_images/_language/fr.png" width="25" height="20"> <img src="./_images/_language/in.png" width="25" height="20"> <img src="./_images/_language/it.png" width="25" height="20"> <img src="./_images/_language/ja.png" width="25" height="20"> <img src="./_images/_language/kr.png" width="25" height="20"> <img src="./_images/_language/pt.png" width="25" height="20"> <img src="./_images/_language/ru.png" width="25" height="20"> <img src="./_images/_language/tr.png" width="25" height="20"> <img src="./_images/_language/zh.png" width="25" height="20"> 


## 🔍 What is this repository about?

Suitefish is a lightweight, free and open-source **app store client for Android**. It connects to a Suitefish catalog server over HTTPS, lists the apps published there, and lets you download and install them directly on your device — outside of the official app stores.

By default the app talks to the official `suitefish.com` catalog, but you can point it at **your own custom server** instead, making it a simple way to distribute and self-host Android apps. The app ships with no ads and adds no tracking of its own.

> [!Warning]
> Suitefish installs software from an online source outside of official app stores. Only connect to servers you fully trust. A wrong, malicious or misconfigured server can expose you to malware or data leaks — you use the app and any custom server entirely at your own risk.

This repository holds the full source code, build assets and release artifacts for the Android app.

<img src="./_screenshots/demo.png" style="max-width: 100%;">

## ✨ Features

- **Store tab** — browse the remote catalog, search by name and filter by category.
- **Installed tab** — see which catalog apps are installed and which have updates available.
- **Download & install** — fetch APKs from the catalog server and install them via Android's package installer, with guided help for the "unknown sources" permission. Downloads continue in the background, with a notification that shows the progress and lets you cancel.
- **Update checks** — compare installed versions against the catalog and update with one tap.
- **Checked downloads** — before Android is asked to install anything, the app checks that the download is complete, that it really is the announced app, and that its SHA-256 matches if the server provides one. Anything else is deleted.
- **Custom servers** — use the default `suitefish.com` catalog or connect to your own; HTTPS is required and enforced. For a server of your own with a self-signed certificate there is an optional, explicitly-confirmed switch: the app remembers that certificate and refuses any other one later.
- **Privacy-friendly** — offline-first local catalog, no ads, no in-app tracking; risk and privacy notices shown on start.
- **Settings** — switch servers, reset local data (catalog, cached images, downloaded APKs), revisit the help notices and find the donation link at any time.

## 🤖 Made with AI

Suitefish is made with the help of AI: Claude, a language model by Anthropic. Bugfish decides what the app should do and what gets published; AI does a large part of the work on the code, the web interface, the texts, the translations and this documentation. The app says so too, on its **About** page.

What this means for you:

- **Mistakes are possible**, as in any software. If something looks wrong, including a translation, please [open an issue](https://github.com/bugfishtm/suitefish-android/issues). For security problems, see [SECURITY.md](SECURITY.md).
- **You can check everything.** The full source code is in this repository.
- **The app itself contains no AI.** It does not send your data to an AI service; it only talks to the catalog server you choose.

## 🌐 Web interface: run your own server

> [!IMPORTANT]
> The web interface will later move to the repository [bugfishtm/suitefish-cms](https://github.com/bugfishtm/suitefish-cms). Until then you find it here, in the [`_webinterface`](./_webinterface) folder. After the move, new versions will only appear there. Servers that are already running are not affected.

The [`_webinterface`](./_webinterface) folder contains a PHP website that turns your own web space into a Suitefish server. You upload Android apps in its admin area, and the app then lists, installs and updates them from there, without any change to the app. The same server also works for [Suitefish for Windows](https://github.com/bugfishtm/suitefish-windows). Visitors get a public home page with the downloads of both apps and lists of your software; every part of it can be customized, switched off, or made internal. Sign-in supports two-factor authentication, which you can require for everyone. It needs PHP 8.1 or newer and no database server. See the [web interface README](./_webinterface/README.md) for installation.

## 🚀 Building from source

The Android project lives in the [`_source`](./_source) folder and uses the Gradle wrapper.

```bash
cd _source
./gradlew :app:assembleRelease   # or assembleDebug
./gradlew :app:testDebugUnitTest # unit tests
```

The release APK is written to `_source/app/build/outputs/apk/release/`. Without a `keystore.properties` file the release build is signed with the **debug key** of your computer, which is only good for testing. To distribute it, create `_source/keystore.properties` with `storeFile`, `storePassword`, `keyAlias` and `keyPassword` of your own keystore. Never commit that file or the keystore.

- **Minimum Android:** 7.0 (API 24) · **Target:** API 37
- **Language:** Java · **Build system:** Gradle (Android Gradle Plugin)

## 💛 Donate

Suitefish is free. If you like it, you can donate for the app or for good causes: **[bugfish.eu/donate](https://bugfish.eu/donate)**. The app has the same link under **Settings**.

## ❓ Support Channels

If you encounter any issues or have questions while using this software, feel free to contact us:

- **GitHub Issues** is the main platform for reporting bugs, asking questions, or submitting feature requests: [https://github.com/bugfishtm/suitefish-android/issues](https://github.com/bugfishtm/suitefish-android/issues)
- **Discord Community** is available for live discussions, support, and connecting with other users: [Join us on Discord](https://discord.com/invite/xCj7AEMmye)  
- **Email support** is recommended only for urgent security-related issues: [security@bugfish.eu](mailto:security@bugfish.eu)

## 📁 Repository Structure 

This table provides an overview of key files and folders related to the repository. Click on the links to access each file for more detailed information. If certain folders are missing from the repository, they are irrelevant to this project.

| Document Type | Description |
|----|-----|
| .github | Folder containing GitHub configuration, issue/PR templates and workflow files. |
| [.github/CODE_OF_CONDUCT.md](./.github/CODE_OF_CONDUCT.md) | Community guidelines for participation. |
| .gitattributes | Git configuration file for repository attributes (dev use). |
| .gitignore | Git configuration file for ignored files/folders (dev use). |
| [_source](./_source) | The Android Studio / Gradle project — full app source code. |
| [_releases](./_releases) | The current release: the APK and its source code. |
| [_changelogs](./_changelogs) | Per-version changelog files. |
| [_screenshots](./_screenshots) | Screenshots of the app. |
| [_images](./_images) | Image and branding assets. |
| [_webinterface](./_webinterface) | PHP web interface to run your own Suitefish server for Windows and Android. Will later move to [bugfishtm/suitefish-cms](https://github.com/bugfishtm/suitefish-cms). |
| [docs](./docs) | Documentation. |
| [_licenses](./_licenses) | License texts for bundled third-party libraries. |
| _archive | Archived and test assets (dev use). |
| github_reset.bat | Batch script to reset the repository (dev use). |
| github_update.bat | Batch script to update the repository (dev use). |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Guidelines and instructions for contributors. |
| [CHANGELOG.md](CHANGELOG.md) | Main changelog file summarizing project changes. |
| [SECURITY.md](SECURITY.md) | Security policy and reporting instructions. |
| [LICENSE.md](LICENSE.md) | Project license and usage terms. |
| [README.md](README.md) | Main readme file (you are currently viewing this). |

## 🧩 Third-Party Components &amp; Licenses

The app is built on the following open-source libraries, which are bundled into the release APK. Each remains under its own license — refer to the respective project for the full terms, and see the [`_licenses`](./_licenses) folder.

| Component | Used for | License |
|----|----|----|
| [AndroidX Activity](https://developer.android.com/jetpack/androidx/releases/activity) | Activity APIs and lifecycle | Apache-2.0 |
| [AndroidX AppCompat](https://developer.android.com/jetpack/androidx/releases/appcompat) | Backward-compatible UI components | Apache-2.0 |
| [Material Components for Android](https://github.com/material-components/material-components-android) | Material Design UI widgets | Apache-2.0 |
| [AndroidX ConstraintLayout](https://developer.android.com/jetpack/androidx/releases/constraintlayout) | Flexible layout engine | Apache-2.0 |
| [AndroidX RecyclerView](https://developer.android.com/jetpack/androidx/releases/recyclerview) | Efficient scrolling lists | Apache-2.0 |
| [AndroidX SwipeRefreshLayout](https://developer.android.com/jetpack/androidx/releases/swiperefreshlayout) | Pull-to-refresh gesture | Apache-2.0 |

Testing tooling (JUnit, AndroidX Test, Espresso) is used during development only and is **not** shipped in the release APK.

## 📜 License Information

Suitefish is released under the **GNU General Public License v3.0**. The full license can be found in the [LICENSE.md](LICENSE.md) file. 

🐟 Bugfish 
