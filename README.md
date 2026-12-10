# Shows DGS: permission-aware, server-driven UI with Netflix DGS

A GraphQL service built with **Java 21, Spring Boot 4, and the [Netflix DGS framework](https://netflix.github.io/dgs/)** that decides *what the UI looks like* based on who is asking.

Two profile types share one catalog of TV shows:

- **Parent (adult)** gets the full catalog **plus parental-control components**: set a child's maturity limit, hide specific shows.
- **Child** gets **only a menu of shows to watch**, filtered by the limits a parent has set.

The client never decides which controls to show. It asks for a screen, and the server returns an ordered list of typed UI components (a GraphQL interface with concrete types such as `ShowRow`, `HeroBanner`, `RatingLimitSelector`). The client renders whatever it receives. When a parent changes a setting, the child's screen changes too, with no client release needed.

> **Status:** work in progress. See the [roadmap](#roadmap) for what is done and what is next.

## What this project demonstrates

- **Schema-first GraphQL with DGS:** queries, mutations, interfaces/unions, codegen, DataLoaders, and query tests.
- **Server-driven UI:** UI components are modeled in the GraphQL schema, not as untyped JSON.
- **Authorization enforced on the server:** role checks on mutations, and content filtering in the data layer, so a hand-written query can't get around the UI.
- **Modern Java:** records, sealed interfaces, and pattern-matching `switch` (Java 21).
- **A reproducible environment:** the whole stack runs in Docker. No local Java or Node install is needed.

## Architecture

```mermaid
flowchart LR
    subgraph Client["web (React + TypeScript), planned"]
        R[Component registry<br/>__typename → React component]
    end
    subgraph API["api (Spring Boot 4 + DGS 11)"]
        G[/graphql/] --> F[Data fetchers]
        F --> S[Screen builder<br/>role → components]
        F --> J[JPA repositories]
    end
    DB[(Postgres 18<br/>Flyway migrations + seed)]
    R -- "query screen(name)" --> G
    J --> DB
```

## Tech stack

| Layer | Choice |
|---|---|
| Language | Java 21 (Eclipse Temurin) |
| Framework | Spring Boot 4.0.x, Netflix DGS 11.x |
| Build | Gradle (Kotlin DSL) via the Gradle wrapper |
| Database | PostgreSQL 18, Flyway migrations, Spring Data JPA |
| Client (planned) | React + TypeScript + Vite |
| Runtime | Docker Compose |

## Running locally

Prerequisite: Docker Desktop.

```bash
docker compose up          # starts Postgres, then the API (the first run downloads dependencies and is slow)
```

- Web app: http://localhost:5173
- GraphiQL: http://localhost:8080/graphiql
- GraphQL endpoint: http://localhost:8080/graphql

Try:

```graphql
{ shows { title releaseYear } }
```

Demo logins (dev seed data only):

| Household | Email | Password | Profiles (PIN) |
|---|---|---|---|
| Rivera | `rivera@example.com` | `rivera-demo` | Maria (1111), Daniel (2222), Sofia, Leo, Mia |
| Chen | `chen@example.com` | `chen-demo` | Wei (3333), Lily |

Useful commands:

```bash
docker compose restart api                              # pick up Java changes
docker compose logs -f api                              # follow API logs
docker compose run --rm api ./gradlew test              # run tests in the container
docker compose down -v                                  # stop and wipe the database (re-seeds on next start)
```

## Design decisions

- **Docker-only toolchain.** The API runs `./gradlew bootRun` inside `eclipse-temurin:21-jdk`, with source bind-mounted. Gradle caches and build output live in named volumes to keep bind-mount I/O low.
- **Spring Boot 4.0.x, not 4.1.** The DGS starter currently supports Boot `>=4.0.0 <4.1.0`, so the Boot version is pinned to match.
- **Gradle over Maven.** DGS codegen is built for Gradle first, and incremental builds keep rebuild times low.
- **Postgres + Flyway instead of an in-memory DB.** Schema and seed data are versioned migrations, so `down -v` gives a clean, reproducible dataset.
- **Schema and demo data are kept apart.** Versioned schema migrations (`db/migration`) run in every environment. The demo seed (`db/seed`) is loaded only by the `dev` profile, so it could never run in production.
- **`profile_type` enum, not an `is_parent` flag.** Any adult profile can manage the child profiles in its own household, so no parent-to-child link table is needed. Seeding two households makes cross-household access testable.
- **Data minimization.** Profiles store a display name, an avatar key, and a maturity limit. No date of birth or other personal details: no feature needs them, and children's data is legally sensitive.
- **UI layout is computed, not stored.** The database holds only the state that components display and change (limits, hidden shows). Which components a viewer gets is decided in code for each request.
- **UI components as GraphQL types.** Typed components give the client compile-time safety, and an unknown-type fallback lets the server ship new components without breaking older clients.

## Roadmap

### Phase 0: Environment
- [x] Docker Compose stack (Postgres 18 + Temurin 21 JDK)
- [x] Generate a Spring Boot 4 + DGS project with Gradle (Kotlin DSL)
- [x] Getting-started `shows` query running in GraphiQL

### Phase 1: Data and seeding
- [x] Flyway `V1` schema: `account` (household), `profile` (ADULT/CHILD, optional `max_rating`), `show`, `profile_hidden_show`
- [x] Dev-only seed (`db/seed`, repeatable `R__` migration, `dev` profile): 26 shows across all six ratings, two households (2 adults + 3 children; 1 adult + 1 child)
- [x] JPA entities and Spring Data repositories
- [x] Replace the in-memory list with database-backed queries

### Phase 2: GraphQL domain
- [x] Domain schema: `Show`, `Profile`, `MaturityRating`, `ProfileType`
- [x] Switch to codegen-generated types
- [x] Mutations: `setMaxRating`, `hideShow`, `unhideShow`
- [x] DataLoader for a profile's hidden shows (avoid N+1 queries)

### Phase 3: Roles and authorization
- [x] Flyway `V2`: account credentials (`email` unique, `password_hash` stored with BCrypt)
- [x] Spring Security: log in as an account, then choose a profile ("Who's watching?")
- [x] Optional profile PIN on adult profiles (`pin_hash`), so a child can't switch to a parent profile
- [x] `@PreAuthorize` on parent-only mutations
- [x] Household ownership check in `ParentalControlsService`: an adult can manage only children in their own household; cross-household ids return "not found" (prevents IDOR)
- [x] Scope the `profiles` query to the logged-in household
- [x] Server-side filtering of the child catalog by maturity limit and hidden shows

### Phase 4: Server-driven UI
- [x] `UiComponent` interface and concrete component types
- [x] `screen(name)` query, with the server choosing components by role
- [x] Model components with sealed interfaces + pattern-matching `switch`

### Phase 5: Tests
- [x] `DgsQueryExecutor` tests: child sees no restricted shows (`ShowsDataFetcherTests`, `ScreenTests`)
- [x] Child receives no control components (`ScreenTests`)
- [x] Child calling a parent mutation is rejected (`ParentalControlsMutationTests`)
- [x] End-to-end HTTP tests: real login form, session cookie, 401 for anonymous API calls, PIN, session-id rotation (`HttpSecurityTests`)
- [x] Plain unit tests for domain rules, no Spring (`DomainTests`)

### Phase 6: Client
- [x] `web` service in Compose (Vite + React + TypeScript)
- [x] GraphQL client with fragments per component type
- [x] Component registry with an unknown-type fallback
- [x] "Who's watching?" profile switcher

### Phase 7: Polish
- [ ] Demo GIF: parent changes a limit → child's menu updates
- [ ] Production-style multi-stage Dockerfile
- [ ] nginx container: serve the built web app and proxy `/graphql`, `/login`, `/logout` to the API (same origin, like the Vite proxy in development)
- [ ] CI: build and test on push

## Notes

Show titles are used for demo purposes only. No artwork or branding is included; tiles are generated in the client. This is a personal learning project and is not affiliated with Netflix.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
