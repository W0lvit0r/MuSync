# MuSync

[English](README.md) · **Deutsch**

**Eine Begleit-App für Pen-&-Paper-Gruppen: ein gemeinsamer Ort für eine D&D-5e-Kampagne, mit Musik und Atmosphäre, die live auf allen Geräten der Spieler synchron läuft.**

MuSync entstand aus einem Problem an meinem eigenen Spieltisch: Als Spielleiter wollte ich ein Kampfthema oder Regengeräusche starten und sie bei allen Spielern im selben Moment abspielen, egal ob sie am Tisch sitzen oder online dabei sind. Daraus ist ein vollständiger Kampagnen-Hub geworden, den meine Gruppen in ihren Sessions nutzen.

> Screenshots: *folgen* <!-- docs/screenshots/… -->

## Status

MuSync läuft als **geschlossene Beta** mit meinen eigenen Pen-&-Paper-Gruppen. Neue Accounts lassen sich nur mit einem Einladungscode anlegen, eine öffentliche Registrierung gibt es nicht. Wer es ausprobieren möchte, kann es lokal starten (siehe [Lokal starten](#lokal-starten)).

## Funktionen

| Bereich | Was es kann |
|---|---|
| **Musik-Sync** | Die Spielleitung steuert Playlists, Ambience-Ebenen und ein Soundboard; Play/Pause/Skip wird per WebSocket (STOMP) an alle Clients verteilt, sodass alle synchron bleiben. |
| **Charakterbögen** | Vollständiger 5e-Charaktereditor (Spezies, Klassen & Unterklassen, Hintergründe, Talente, Übungen, Zustände), berechnete Bogenwerte und Import bestehender PDF-Charakterbögen. |
| **Zauber** | Zauberlisten und Zauberbücher, Zauberplätze, Regeln für das Wirken auf höheren Graden. |
| **Inventar & PotionCraft** | Gegenstandskatalog, Inventare pro Charakter und ein Crafting-System, in dem Spieler Rezepte lernen und gemeinsam Tränke brauen. |
| **Kampagnen-Tools** | Session-Notizen mit Bildern (Rich-Text-Editor), Terminplanung, ein Consent-Sheet für Safety Tools, Anwesenheitsanzeige, Musikwünsche. |
| **Accounts** | Login mit JWT, Einladungscodes für Kampagnen, Passwort-Reset per E-Mail. |

## Tech-Stack

**Backend** — Java 17, Spring Boot 3.4, Spring WebSocket (STOMP), PostgreSQL, Flyway-Migrationen, Apache PDFBox, Maven-Multi-Modul-Build, Docker
**Frontend** — React 19, TypeScript, Vite, Tailwind CSS, Tiptap, als Desktop-App mit **Tauri 2** gebaut
**Tests** — JUnit (inkl. Migrationstests gegen echtes PostgreSQL), Vitest + React Testing Library

## Aufbau des Repositorys

```
MusicSync/MusicSync/            Spring-Boot-Backend (Maven-Multi-Modul)
├── musicsync-common/           gemeinsamer Code
├── musicsync-server/           REST- und WebSocket-Server, Flyway-Migrationen, Seed-Daten
├── curation/                   Node-Skripte, die SRD-Quelldaten in Seed-Dateien umwandeln
└── docs/                       API-Verträge und Leitfaden für Datenbankmigrationen
MusicSync Frontend/
└── music-sync-frontend/        React- + Tauri-Desktop-Client
```

## Lokal starten

**Voraussetzungen:** JDK 17, Maven, Node 20+, PostgreSQL, Rust-Toolchain (für den Tauri-Build).

```bash
# Backend
cd MusicSync/MusicSync
# DB-, Mail- und JWT-Einstellungen in config/application.properties (gitignored) hinterlegen,
# JWT_SECRET muss gesetzt sein
mvn spring-boot:run -pl musicsync-server

# Frontend (Dev-Server im Browser)
cd "MusicSync Frontend/music-sync-frontend"
npm install
npm run dev

# Frontend als Desktop-App
npm run tauri dev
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
