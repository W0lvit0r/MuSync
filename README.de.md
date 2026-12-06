# MuSync

[English](README.md) · **Deutsch**

[![CI](https://github.com/W0lvit0r/MusyncMonoRepo/actions/workflows/ci.yml/badge.svg)](https://github.com/W0lvit0r/MusyncMonoRepo/actions/workflows/ci.yml)

**Eine Begleit-App für Pen-&-Paper-Gruppen: Musik, Atmosphäre und Soundeffekte laufen live und synchron auf allen Geräten der Spieler. Daraus wächst ein Werkzeug, mit dem Gruppen ihre ganze Kampagne führen können.**

MuSync entstand aus einem Problem an meinem eigenen Spieltisch. Als Spielleiter wollte ich ein Kampfthema oder Regengeräusche starten, und alle sollten es im selben Moment hören, egal ob sie am Tisch sitzen oder online dabei sind. Wir haben es mit Spotifys „Listen Along“ versucht, aber das war für unsere Sessions nie zuverlässig genug. Also habe ich MuSync gebaut. Der Musik-Sync funktioniert heute und läuft in meinen Sessions; drumherum baue ich die übrigen Werkzeuge für eine Kampagne.

## Status

MuSync läuft als **geschlossene Beta** mit meinen eigenen Pen-&-Paper-Gruppen. Neue Accounts lassen sich nur mit einem Einladungscode anlegen, eine öffentliche Registrierung gibt es nicht. Die Screenshots unten zeigen den aktuellen Stand.

Der Musik-Sync ist der Schwerpunkt und regelmäßig im Einsatz. Die übrigen Kampagnen-Werkzeuge sind noch in Arbeit.

## Eine Session mit MuSync

**1. Einloggen.** Während der Beta gibt es Accounts nur auf Einladung.

<p align="center"><img src="docs/screenshots/01-login.png" alt="Login" width="460"></p>

**2. Kampagne wählen.** Per Code der Kampagne von Freund*innen beitreten oder eine eigene anlegen. Die Krone markiert Kampagnen, die man selbst leitet.

<p align="center"><img src="docs/screenshots/02-campaigns.png" alt="Kampagnenliste mit Beitreten und Neu anlegen" width="900"></p>

**3. Das Kampagnen-Dashboard öffnen.** Es zeigt, wer online ist, und führt zu den Werkzeugen der Kampagne. MuSync ist im Einsatz, die übrigen Kacheln sind im Bau (siehe [Das große Ganze](#das-große-ganze)).

<p align="center"><img src="docs/screenshots/03-campaign-dashboard.png" alt="Kampagnen-Dashboard mit Spielern online und Werkzeug-Kacheln" width="700"></p>

**4. Die Spielleitung setzt die Szene.** Links die Playlists, in der Mitte ein Soundboard für einzelne Effekte wie Donner, rechts die Ambience-Loops. Hier läuft ein Track aus *Astral Shores* zusammen mit *Gentle Waves* und *Light Rain*, jede Ebene mit eigener Lautstärke. Jedes Play, Pause, Skip und jede Änderung geht per WebSocket an alle Spielenden.

<p align="center"><img src="docs/screenshots/04-musync-dm-view.png" alt="Dashboard der Spielleitung mit Playlists, Soundboard und Ambience" width="900"></p>

**5. Alle hören dasselbe.** Die Spielenden sehen, was gerade läuft, und stellen die Lautstärke für Musik, Soundboard und jede Ambience-Ebene für sich ein, ohne sie bei anderen zu ändern.

<p align="center"><img src="docs/screenshots/05-musync-player-view.png" alt="Spieleransicht mit laufendem Track und Lautstärkereglern" width="520"></p>

## Ausblick

### Als Nächstes für MuSync

- **Musikwünsche** von Spielenden an die Spielleitung
- **Szenen:** Musik, Ambience und Soundeffekte bündeln und eine gespeicherte Szene auf Knopfdruck starten, statt Playlist und passendes Ambience einzeln herauszusuchen
- **Makro-Unterstützung**, z. B. für Stream Decks
- **Gezielte Soundeffekte**, die nur bei einzelnen Spielenden statt bei allen abgespielt werden
- **Song-Uploads**, damit die Spielleitung lokale Musik mit den Spielenden teilen kann
- **Freies Hören**, ohne erst einer Session beizutreten, wie bei einem normalen Musikplayer
- **Designs**, aus denen Spielleitung und Spielende wählen können

### Das große Ganze

Im kommenden Jahr soll MuSync mehr werden als ein Dienst zur Musiksynchronisation: ein Ort, an dem Gruppen ihre komplette Kampagne planen, verwalten und um sinnvolle Werkzeuge erweitern. Teile davon gibt es schon im Code und werden gerade ausgebaut:

- **Charaktere** anlegen und bestehende D&D-Charakterbögen (PDF) importieren
- **Inventar** für jeden Charakter und für die Gruppe
- **Notizen**, persönlich und gemeinsam mit der Gruppe
- **DM-Bereich**, um ohne Umwege Homebrew (Monster, Gegenstände, …) zu schreiben
- **PotionCraft:** gemeinsam Rezepte lernen und Tränke brauen
- **Terminfindung** für die nächste Session, ohne langes Hin und Her im Gruppenchat
- **Consent Sheets**, die die Spielleitung anlegt und die Spielenden ausfüllen

## Tech-Stack

**Backend:** Java 17, Spring Boot 3.4, Spring WebSocket (STOMP), PostgreSQL, Flyway-Migrationen, Apache PDFBox, Maven-Multi-Modul-Build, Docker
**Frontend:** React 19, TypeScript, Vite, Tailwind CSS, Tiptap, als Desktop-App mit **Tauri 2** gebaut
**Tests & CI:** JUnit (inkl. Migrationstests gegen echtes PostgreSQL per Testcontainers), Vitest + React Testing Library, GitHub Actions

## Sicherheit

- Zustandslose JWT-Authentifizierung: Die User-ID kommt aus dem geprüften Token, nie aus der Anfrage.
- Jede Kampagnen-Route und jedes WebSocket-Abo prüft die Mitgliedschaft; Aktionen der Spielleitung prüfen den Besitz der Kampagne.
- Registrierung nur mit Einladung: Einladungscodes gelten einmal, neue Accounts werden von Hand freigeschaltet.
- Codes zum Zurücksetzen des Passworts sind zufällig, werden gehasht gespeichert, laufen nach 30 Minuten ab und funktionieren nur einmal.
- Rate-Limits für Login und Passwort-Reset.

## Aufbau des Repositorys

```
MusicSync/MusicSync/            Spring-Boot-Backend (Maven-Multi-Modul)
├── musicsync-common/           gemeinsamer Code
├── musicsync-server/           REST- und WebSocket-Server, Flyway-Migrationen, Seed-Daten
├── curation/                   Node-Skripte, die SRD-Quelldaten in Seed-Dateien umwandeln
└── docs/                       API-Verträge und Leitfaden für Datenbankmigrationen
MusicSync Frontend/
└── music-sync-frontend/        React- + Tauri-Desktop-Client
docs/screenshots/               die Screenshots dieser README
```

## Hinweise für Entwickler

MuSync ist noch nicht zum Selbst-Hosten aufbereitet: Zum Betrieb braucht es eine eigene PostgreSQL-Datenbank, einen Mailserver und eigene Audiodateien. Zur Orientierung, so werden die Teile gebaut und gestartet:

```bash
# Backend: Java 17, Maven; braucht config/application.properties (gitignored)
# und JWT_SECRET (mindestens 32 Zeichen) als Umgebungsvariable
cd MusicSync/MusicSync && mvn spring-boot:run -pl musicsync-server

# Frontend: Node 20+, Rust-Toolchain für Tauri
cd "MusicSync Frontend/music-sync-frontend" && npm install && npm run tauri dev
```

## Architektur

- Der Server ist nach Fachbereichen gegliedert (`MuSync`, `CharacterSheet`, `Spells`, `Inventory`, `PotionCraft`, `Scheduling`, `Notes`, …), jeweils mit eigenen Controllern, Services, Repositories und Entities.
- Das Datenbankschema wird mit Flyway versioniert; Regeldaten werden aus kuratierten JSON-Dateien geladen, die die Skripte in `curation/` erzeugen.
- Live-Funktionen (Musik, Ambience, Soundboard, Anwesenheit) laufen über STOMP-Topics pro Kampagne, z. B. `/topic/campaign/{id}/music`.

## Entwickelt mit KI-Unterstützung

MuSync ist bewusst zusammen mit einem KI-Coding-Assistenten (Claude Code) entstanden: Ich wollte lernen, KI-Werkzeuge in echter Softwareentwicklung sicher einzusetzen. Commits, die mit seiner Hilfe entstanden sind, tragen den Vermerk `Co-Authored-By: Claude`. Idee, Anforderungen und die Entscheidungen, was wie gebaut wird, kommen von mir; jede Änderung muss vor dem Merge die Testsuite und die CI bestehen.

## Rechtliches

This work includes material from the System Reference Document 5.1 ("SRD 5.1") by Wizards of the Coast LLC, available at https://dnd.wizards.com/resources/systems-reference-document. The SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

MuSync ist ein inoffizielles Fanprojekt und steht in keiner Verbindung zu Wizards of the Coast.

## Autor

Niklas „Roe“ Wolf · [roefolio.de](https://roefolio.de) · [github.com/w0lvit0r](https://github.com/w0lvit0r)
