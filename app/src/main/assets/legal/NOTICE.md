# NOTICE – JustReadMe / Vellum

## Herkunft und Lizenz

Dieses Programm ist ein **veränderter Fork** von **Episteme Reader**
(https://github.com/Aryan-Raj3112/episteme), Copyright (C) 2026 Episteme / Aryan Raj,
veröffentlicht unter der **GNU Affero General Public License, Version 3 oder später (AGPL-3.0-or-later)**.

Dieser Fork steht ebenfalls unter der AGPL-3.0-or-later. Den vollständigen Lizenztext findest du in
der Datei `LICENSE` bzw. in der App unter Info → Lizenzen.

Basis: Episteme Version 1.0.58.
Änderungen durch Mulka seit 2026 (Stand dieser Notiz: 2026-12-07), unter anderem:
Entfernung von Account-, Cloud-, TTS-, Übersetzungs- und Hörbuch-Funktionen, Regal-Konzept mit
Autoren- und Reihen-Regalen, Schlagwort-/Reihen-Verwaltung, Lese-Statistik, Web-Import
(Webnovels), Server-Anbindung (OPDS, Calibre-Web, Komga), Backup, neuer Startbildschirm,
Hintergrund-Auswahl und **E-Ink-Modus**.
Welche Zeile genau wann geändert wurde, zeigt die Git-Historie dieses Repositorys.

## Quellcode (AGPL-3.0 §6 und §13)

Den vollständigen, passenden Quellcode jeder veröffentlichten Version erhältst du im
Repository dieses Projekts. Die App zeigt unter Info die Adresse und den Commit des jeweiligen
Builds an. Der Quellcode des Originals liegt unter https://github.com/Aryan-Raj3112/episteme.

## Urheberrechte in Quelldateien

- Dateien mit dem Hinweis „Copyright (C) 2026 Episteme“ stammen aus Episteme.
- Dateien mit „Copyright (C) 2026 Mulka“ wurden für diesen Fork geschrieben.
- Beides ist AGPL-3.0-or-later.

## Namen und Marken

Die AGPL gibt keine Rechte an Namen, Logos oder Store-Auftritten von Episteme. Dieser Fork ist
kein offizielles Episteme-Produkt.

## Fremdkomponenten (Auswahl, jeweils mit eigener Lizenz)

- libmobi – LGPL-3.0 (`app/src/main/cpp/libmobi/COPYING`)
- woff2, brotli – MIT (`app/src/main/cpp/woff2/`)
- md4c – MIT (`app/src/main/cpp/md4c/LICENSE.md`)
- pdfium / pdfiumandroid – BSD-3-Clause / Apache-2.0
- jsoup – MIT; Coil, Timber, Room, Jetpack Compose, kotlinx – Apache-2.0
- commonmark – BSD-2-Clause; material-kolor – MIT
- Weitere Bibliotheken laut `app/build.gradle.kts` und `shared/build.gradle.kts` unter ihren jeweiligen Lizenzen.
