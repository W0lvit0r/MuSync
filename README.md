# MuSync

**English** · [Deutsch](README.de.md)

[![CI](https://github.com/W0lvit0r/MusyncMonoRepo/actions/workflows/ci.yml/badge.svg)](https://github.com/W0lvit0r/MusyncMonoRepo/actions/workflows/ci.yml)

**A companion app for pen-and-paper groups: music, ambience and sound effects synced live to every player's device, and growing into a hub for running a whole campaign.**

MuSync started with a single problem from my own table: as the DM, I wanted to start a battle theme or a rain ambience and have it play for every player at the same moment, whether they sit at my table or join remotely. That part, the music sync, works today and is in use at my sessions. Around it I'm building the rest of a campaign toolkit.

![The DM's MuSync dashboard: playlists, soundboard and ambience layers](docs/screenshots/04-musync-dm-view.png)

## Status

MuSync is running as a **closed beta** with my own pen-and-paper groups. New accounts can only be created with an invite code, so there is no public sign-up. The screenshots below show the current state.

The music sync is the main focus and is in regular use. The other campaign tools are work in progress.

## MuSync: music sync (in use)

| | |
|---|---|
| **DM dashboard** | Playlists with play and shuffle, a soundboard for one-off effects (thunder, earthquake, …) and an ambience board, each organised in tabs. |
| **Layered audio** | One music track and several ambience loops at once (e.g. *Gentle Waves* + *Light Rain*), each with its own volume. |
| **Live sync** | Play, pause, skip and every soundboard or ambience change is broadcast over WebSockets, so all players hear the same thing at the same moment. |
| **Player view** | Shows what's playing and lets each player set their own volume for music, soundboard and every ambience layer. |
| **Campaigns** | Create a campaign or join one with a code; the campaign dashboard shows who is online. |

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/05-musync-player-view.png" alt="Player view with the running track, soundboard and ambience volume sliders"></td>
    <td width="50%"><img src="docs/screenshots/03-campaign-dashboard.png" alt="Campaign dashboard with players online and the tool tiles"></td>
  </tr>
  <tr>
    <td align="center"><sub>Player view: what's playing, with personal volume controls</sub></td>
    <td align="center"><sub>Campaign dashboard: players online and the campaign's tools</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/screenshots/01-login.png" alt="Login screen"></td>
    <td width="50%"><img src="docs/screenshots/02-campaigns.png" alt="Campaign list with join and create buttons"></td>
  </tr>
  <tr>
    <td align="center"><sub>Login</sub></td>
    <td align="center"><sub>Your campaigns: join one with a code or create your own</sub></td>
  </tr>
</table>

## Roadmap

### Next for MuSync

- **Song requests** from players to the DM
- **Scenes:** bundle music, ambience and sound effects and start a saved scene with one click, instead of picking the playlist and the matching ambience separately
- **Macro support**, e.g. for Stream Decks
- **Targeted sound effects** that play for individual players instead of everyone
- **Song uploads**, so the DM can share local music with the players
- **Free listening** without joining a session first, like a regular music player
- **Themes** that DMs and players can choose from

### The bigger picture

Over the coming year, MuSync is meant to become more than a music sync service: a place where groups plan, run and extend their entire campaign. Parts of this already exist in the codebase and are being built out:

- **Characters:** create characters and import existing D&D character sheets (PDF)
- **Inventory** for each character and for the party
- **Notes**, personal and shared with the group
- **DM workspace** for writing homebrew (monsters, items, …) without friction
- **PotionCraft:** learn recipes and brew potions together
- **Scheduling** to find the next session date without the group chat back-and-forth
- **Consent sheets** that the DM sets up and players fill in

## Tech stack

**Backend:** Java 17, Spring Boot 3.4, Spring WebSocket (STOMP), PostgreSQL, Flyway migrations, Apache PDFBox, Maven multi-module build, Docker
**Frontend:** React 19, TypeScript, Vite, Tailwind CSS, Tiptap, packaged as a desktop app with **Tauri 2**
**Testing & CI:** JUnit (incl. migration tests against real PostgreSQL via Testcontainers), Vitest + React Testing Library, GitHub Actions

## Security

- Stateless JWT auth: the user id is taken from the verified token, never from the request.
- Every campaign route and every WebSocket subscription checks campaign membership; DM-only actions check ownership.
- Invite-only sign-up with single-use codes and manual approval.
- Password reset codes are random, stored hashed, expire after 30 minutes and work once.
- Rate limits on login and password reset.

## Repository layout

```
MusicSync/MusicSync/            Spring Boot backend (Maven multi-module)
├── musicsync-common/           shared code
├── musicsync-server/           REST + WebSocket server, Flyway migrations, seed data
├── curation/                   Node scripts that turn SRD source data into seed files
└── docs/                       API contracts and database migration guide
MusicSync Frontend/
└── music-sync-frontend/        React + Tauri desktop client
docs/screenshots/               the screenshots in this README
```

## Development notes

MuSync isn't packaged for self-hosting yet: running it needs your own PostgreSQL database, mail server and audio files. For reference, this is how the pieces are built and started:

```bash
# Backend: Java 17, Maven; needs config/application.properties (gitignored)
# and JWT_SECRET (at least 32 characters) in the environment
cd MusicSync/MusicSync && mvn spring-boot:run -pl musicsync-server

# Frontend: Node 20+, Rust toolchain for Tauri
cd "MusicSync Frontend/music-sync-frontend" && npm install && npm run tauri dev
```

## Architecture notes

- The server is organised by feature (`MuSync`, `CharacterSheet`, `Spells`, `Inventory`, `PotionCraft`, `Scheduling`, `Notes`, …), each with its own controllers, services, repositories and entities.
- The database schema is versioned with Flyway; game rules data is seeded from curated JSON files generated by the scripts in `curation/`.
- Live features (music, ambience, soundboard, presence) use per-campaign STOMP topics, e.g. `/topic/campaign/{id}/music`.

## Legal

This work includes material from the System Reference Document 5.1 ("SRD 5.1") by Wizards of the Coast LLC, available at https://dnd.wizards.com/resources/systems-reference-document. The SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

MuSync is an unofficial fan project and is not affiliated with or endorsed by Wizards of the Coast.

## Author

Niklas "Roe" Wolf · [roefolio.de](https://roefolio.de) · [github.com/w0lvit0r](https://github.com/w0lvit0r)
