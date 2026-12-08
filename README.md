<div align="center">

  <h1>
    <img src="branding/app-icon/png/branding/icon-128.png" height="48" width="48" align="absmiddle" alt="Vellum Reader Icon"/>
    <span>&nbsp;Vellum Reader</span>
  </h1>

  <p>A modern, offline-first, privacy-focused document and e-book reader for mobile and desktop, built with Kotlin Multiplatform and Compose.</p>

  <p><b>Based on <a href="https://github.com/Aryan-Raj3112/episteme">Episteme</a> by Aryan Raj.</b> Vellum is a personal fork; all credit for the original reader goes to the Episteme project.</p>

</div>

<br/>

## Overview

> **Based on Episteme.** Vellum is built on top of [Episteme](https://github.com/Aryan-Raj3112/episteme) ([epistemereader.com](https://epistemereader.com)) by Aryan Raj and is licensed under the same AGPL-3.0. Translations and support links point to the original Episteme project.

Vellum Reader (based on Episteme) is a customizable reader for documents, e-books, comics, and text-heavy files. The app is designed around local-first reading, deep typography controls, flexible layouts, and a consistent Kotlin Multiplatform core across mobile and desktop.

The same core reading experience is available across editions. The main differences are distribution channel, network access, and whether proprietary online services are included.

## Core Features

Available across supported editions unless noted in the edition table:

* **Formats:** PDF, EPUB, MOBI/AZW3, FB2, DOCX, ODT/FODT, TXT, Markdown, HTML, and comic archives.
* **Reading modes:** Paginated reading, vertical scroll, PDF multi-tab reading, PDF reflow, auto-scroll, and musician mode.
* **PDF tools:** Ink annotations, highlighting, erasing, text annotations, and reading-focused PDF controls.
* **Customization:** App themes, reader themes, custom local fonts, typography controls, spacing, margins, and layout tuning.
* **Library tools:** Local folder sync, library organization, bookmarks, progress tracking, and file management.
* **Accessibility:** System text-to-speech, app language selection, and reader settings that adapt to different reading preferences.

## Distribution

This fork is built from source (GitHub Actions workflow in `.github/workflows`). The Play Store, F-Droid, App Store and epistemereader.com builds belong to the original Episteme project, not to this fork.

## Translations

Vellum Reader translations are managed through our [self-hosted Weblate instance](https://translate.epistemereader.com/). Sign in with GitHub to contribute.

<a href="https://translate.epistemereader.com/engage/episteme/"><img src="https://translate.epistemereader.com/widget/episteme/matrix-auto.svg" alt="Translation status"></a>


## Building from Source

1. Clone the repository:
   ```bash
   git clone <URL-dieses-Repositorys>
   cd <Ordner>
   ```

2. Build Android:
   * Open in Android Studio and run the `ossDebug` or `ossOfflineDebug` variant, or
   * Build from the command line:
     ```bash
     ./gradlew assembleOssDebug
     ```
   The APK will be generated at:
   `app/build/outputs/apk/oss/debug/Vellum-oss-v{version}-oss-debug.apk`

3. Build desktop:
   ```bash
   ./gradlew :desktopApp:packageReleaseDistributionForCurrentOS
   ```
   For the offline desktop build, pass:
   ```bash
   ./gradlew :desktopApp:packageReleaseDistributionForCurrentOS -PdesktopFlavor=oss
   ```

## Open Source Libraries

Powered by the Kotlin, Android, and desktop OSS ecosystem:

* **Core and UI:** Kotlin Multiplatform, Compose Multiplatform, AndroidX, Jetpack Compose, Kotlinx Serialization
* **Document engines:** PdfiumAndroidKt, PDFium, libmobi
* **Parsers:** Jsoup, Flexmark, Apache Commons Compress
* **Media and image loading:** Coil, Media3
* **Utilities:** Room, Timber, JNA

## Credits

Vellum is based on [Episteme](https://github.com/Aryan-Raj3112/episteme) by Aryan Raj. The contributors, supporters and translators below belong to the Episteme project.

## Contributors

| Contributor | Contribution |
|---|---|
| <img src="https://github.com/CCerrer.png?size=48" width="24" height="24" valign="middle" alt="CCerrer avatar"> [CCerrer](https://github.com/CCerrer) | Testing and QA |
| <img src="https://github.com/ottozumkeller.png?size=48" width="24" height="24" valign="middle" alt="ottozumkeller avatar"> [ottozumkeller](https://github.com/ottozumkeller) | German translation |
| <img src="https://github.com/TURBOKANTR.png?size=48" width="24" height="24" valign="middle" alt="TURBOKANTR avatar"> [TURBOKANTR](https://github.com/TURBOKANTR) | Turkish translation |
| <img src="https://github.com/eyadalkordy24.png?size=48" width="24" height="24" valign="middle" alt="eyadalkordy24 avatar"> [eyadalkordy24](https://github.com/eyadalkordy24) | Arabic translation |
| <img src="https://github.com/berebara.png?size=48" width="24" height="24" valign="middle" alt="berebara avatar"> [berebara](https://github.com/berebara) | Russian translation |
| <img src="https://github.com/mh4ckt3mh4ckt1c4s.png?size=48" width="24" height="24" valign="middle" alt="mh4ckt3mh4ckt1c4s avatar"> [mh4ckt3mh4ckt1c4s](https://github.com/mh4ckt3mh4ckt1c4s) | French translation |

## Supporters

Thank you to the people helping keep Vellum Reader moving:

| Supporter | Platform |
|---|---|
| <img src="https://github.com/johan13220.png?size=48" width="24" height="24" valign="middle" alt="johan13220 avatar"> [ProgrammerWhoPrograms](https://github.com/johan13220) | GitHub Sponsor |
| <img src="https://github.com/litaeusworks.png?size=48" width="24" height="24" valign="middle" alt="litaeusworks avatar"> [litaeusworks](https://github.com/litaeusworks) | Patreon Member |

## Support the Project

Help make Vellum Reader better:

* [Sponsor on GitHub](https://github.com/sponsors/Aryan-Raj3112)
* [Support on Patreon](https://www.patreon.com/c/epistemereader)
* Star the repository to help visibility
* Report bugs or request features via [GitHub Issues](https://github.com/Aryan-Raj3112/episteme/issues/new/choose)
* Help translate [Vellum Reader](https://translate.epistemereader.com/engage/episteme/)
* Share feedback in [Discussions](https://github.com/Aryan-Raj3112/episteme/discussions)
* Tell a friend

## License

Licensed under the GNU Affero General Public License v3.0 only (AGPL-3.0-only). See the [LICENSE](../LICENSE) file.

## License and source code

This project is a modified fork of [Episteme](https://github.com/Aryan-Raj3112/episteme) and is
licensed under the **GNU AGPL v3 or later** (see [LICENSE](LICENSE)). Attribution, modification
notice and third-party components are listed in [NOTICE.md](NOTICE.md). The app shows the source
address and commit of each build under Info. Not an official Episteme product.
