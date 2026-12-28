# BracketHub

[![Backend](https://img.shields.io/badge/backend-Spring_Boot_3.5-brightgreen.svg?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/)
[![Database](https://img.shields.io/badge/database-PostgreSQL_18-blue.svg?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

> BracketHub is a web application for organizing sports tournaments. Players create teams, organizers run knockout and
> round-robin tournaments, and everyone can follow the matches, standings and statistics.

This repository contains the backend (REST API) and the database.

## The Problem

Small tournaments are often organized with chat groups and spreadsheets. Registrations get lost, the schedule and the
standings are updated by hand, and players do not know what comes next. BracketHub keeps the teams, registrations,
matches and results in one place and does the calculations automatically.

## Key Features

- **Teams.** A captain invites players, manages the roster and registers the team for tournaments.
- **Tournaments.** Single elimination (4, 8 or 16 teams) and round robin (3 to 8 teams), with registration approval.
- **Automatic matches.** All matches are generated at the start, and knockout winners move to the next round.
- **Statistics.** Live standings, tournament summary and results for every team.
- **Notifications.** Invitations, registration decisions, tournament start or cancellation, and match results.
- **Secure accounts.** JWT access tokens with rotating refresh tokens and three roles: user, organizer and administrator.

## Architecture

The backend is a modular monolith: one Spring Boot application, split into modules that use each other only through
their public `api` packages.

```mermaid
flowchart LR
    statistics --> tournament
    statistics --> team
    notification -. events .-> tournament
    notification -. events .-> team
    tournament --> team
    tournament --> auth
    team --> auth
```

| Module | Responsibility |
|---|---|
| `auth` | accounts, login, tokens and roles |
| `team` | sports, teams, members and invitations |
| `tournament` | tournaments, registrations and matches |
| `statistics` | standings, summaries and team statistics |
| `notification` | notifications for the users |

## Technology Stack

| Component | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security |
| Database | PostgreSQL 18, SQL through `JdbcClient` |
| Tests | JUnit 5, MockMvc, Testcontainers |
| Build and tools | Gradle, Docker Compose |

## API Overview

| Path | What it covers |
|---|---|
| `/auth`, `/users/me` | registration, login, tokens and profile |
| `/admin/users` | users and roles, only for administrators |
| `/sports` | the list of sports |
| `/teams`, `/invitations` | teams, members, invitations and team statistics |
| `/tournaments` | tournaments, registrations, matches, standings and summary |
| `/notifications` | notifications of the current user |

Published tournaments, teams, standings and statistics are visible without an account.

## License

This project is licensed under the **MIT License**. See [LICENSE](LICENSE) for details.
