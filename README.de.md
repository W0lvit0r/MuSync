# MuSync

[English](README.md) · **Deutsch**

[![CI](https://github.com/W0lvit0r/MusyncMonoRepo/actions/workflows/ci.yml/badge.svg)](https://github.com/W0lvit0r/MusyncMonoRepo/actions/workflows/ci.yml)

**Eine Begleit-App für Pen-&-Paper-Gruppen: Musik, Atmosphäre und Soundeffekte laufen live und synchron auf allen Geräten der Spieler. Daraus wächst ein Werkzeug, mit dem Gruppen ihre ganze Kampagne führen können.**

MuSync entstand aus einem Problem an meinem eigenen Spieltisch: Als Spielleiter wollte ich ein Kampfthema oder Regengeräusche starten und sie bei allen Spielern im selben Moment abspielen, egal ob sie am Tisch sitzen oder online dabei sind. Dieser Teil, der Musik-Sync, funktioniert heute und läuft in meinen Sessions. Drumherum baue ich die übrigen Werkzeuge für eine Kampagne.

![Das MuSync-Dashboard der Spielleitung: Playlists, Soundboard und Ambience-Ebenen](docs/screenshots/04-musync-dm-view.png)

## Status

MuSync läuft als **geschlossene Beta** mit meinen eigenen Pen-&-Paper-Gruppen. Neue Accounts lassen sich nur mit einem Einladungscode anlegen, eine öffentliche Registrierung gibt es nicht. Die Screenshots unten zeigen den aktuellen Stand.

Der Musik-Sync ist der Schwerpunkt und regelmäßig im Einsatz. Die übrigen Kampagnen-Werkzeuge sind noch in Arbeit.

## MuSync: Musik-Sync (im Einsatz)

| | |
|---|---|
| **Dashboard der Spielleitung** | Playlists mit Abspielen und Zufallswiedergabe, ein Soundboard für einzelne Effekte (Donner, Erdbeben, …) und ein Ambience-Board, jeweils in Tabs sortiert. |
| **Mehrere Ebenen** | Ein Musiktrack und mehrere Ambience-Loops gleichzeitig (z. B. *Gentle Waves* + *Light Rain*), jeweils mit eigener Lautstärke. |
| **Live-Sync** | Play, Pause, Skip und jede Änderung an Soundboard oder Ambience gehen per WebSocket an alle, sodass alle im selben Moment dasselbe hören. |
| **Spieleransicht** | Zeigt, was gerade läuft, und jede Person stellt ihre eigene Lautstärke für Musik, Soundboard und jede Ambience-Ebene ein. |
| **Kampagnen** | Kampagne anlegen oder per Code beitreten; das Kampagnen-Dashboard zeigt, wer online ist. |

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/05-musync-player-view.png" alt="Spieleransicht mit laufendem Track und Lautstärkereglern für Soundboard und Ambience"></td>
    <td width="50%"><img src="docs/screenshots/03-campaign-dashboard.png" alt="Kampagnen-Dashboard mit Spielern online und den Werkzeug-Kacheln"></td>
  </tr>
  <tr>
    <td align="center"><sub>Spieleransicht: was gerade läuft, mit eigenen Lautstärkereglern</sub></td>
    <td align="center"><sub>Kampagnen-Dashboard: wer online ist und die Werkzeuge der Kampagne</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/screenshots/01-login.png" alt="Login"></td>
    <td width="50%"><img src="docs/screenshots/02-campaigns.png" alt="Kampagnenliste mit Beitreten und Neu anlegen"></td>
  </tr>
  <tr>
    <td align="center"><sub>Login</sub></td>
    <td align="center"><sub>Deine Kampagnen: per Code beitreten oder eine eigene anlegen</sub></td>
  </tr>
</table>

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

## Rechtliches

This work includes material from the System Reference Document 5.1 ("SRD 5.1") by Wizards of the Coast LLC, available at https://dnd.wizards.com/resources/systems-reference-document. The SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

MuSync ist ein inoffizielles Fanprojekt und steht in keiner Verbindung zu Wizards of the Coast.

## Autor

Niklas „Roe" Wolf · [roefolio.de](https://roefolio.de) · [github.com/w0lvit0r](https://github.com/w0lvit0r)
