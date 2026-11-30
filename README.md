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

- GraphiQL: http://localhost:8080/graphiql
- GraphQL endpoint: http://localhost:8080/graphql

Try:

```graphql
{ shows { title releaseYear } }
```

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
- **UI components as GraphQL types.** Typed components give the client compile-time safety, and an unknown-type fallback lets the server ship new components without breaking older clients.

## Roadmap

### Phase 0: Environment
- [x] Docker Compose stack (Postgres 18 + Temurin 21 JDK)
- [x] Generate a Spring Boot 4 + DGS project with Gradle (Kotlin DSL)
- [x] Getting-started `shows` query running in GraphiQL

### Phase 1: Data and seeding
- [ ] Flyway `V1` schema: `show`, `profile`, hidden-shows join table
- [ ] Flyway `V2` seed: ~25 shows across all maturity ratings, one parent and one or two child profiles
- [ ] JPA entities and Spring Data repositories
- [ ] Replace the in-memory list with database-backed queries

### Phase 2: GraphQL domain
- [ ] Domain schema: `Show`, `Profile`, `MaturityRating`, `ProfileType`
- [ ] Switch to codegen-generated types
- [ ] Mutations: `setMaxRating`, `setShowHidden`
- [ ] DataLoader for a profile's hidden shows (avoid N+1 queries)

### Phase 3: Server-driven UI
- [ ] `UiComponent` interface and concrete component types
- [ ] `screen(name)` query, with the server choosing components by role
- [ ] Model components with sealed interfaces + pattern-matching `switch`

### Phase 4: Roles and authorization
- [ ] Spring Security with parent and child users
- [ ] `@PreAuthorize` on parent-only mutations
- [ ] Server-side filtering of the child catalog by maturity limit and hidden shows

### Phase 5: Tests
- [ ] `DgsQueryExecutor` tests: child sees no restricted shows
- [ ] Child receives no control components
- [ ] Child calling a parent mutation is rejected

### Phase 6: Client
- [ ] `web` service in Compose (Vite + React + TypeScript)
- [ ] GraphQL client with fragments per component type
- [ ] Component registry with an unknown-type fallback
- [ ] "Who's watching?" profile switcher

### Phase 7: Polish
- [ ] Demo GIF: parent changes a limit → child's menu updates
- [ ] Production-style multi-stage Dockerfile
- [ ] CI: build and test on push

## Notes

Show titles are used for demo purposes only. No artwork or branding is included; tiles are generated in the client. This is a personal learning project and is not affiliated with Netflix.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
