# Shows DGS: permission-aware, server-driven UI with Netflix DGS

A small streaming-catalog app where **the server decides what the UI looks like** for whoever is watching. The backend is **Java 21, Spring Boot 4 and the [Netflix DGS framework](https://netflix.github.io/dgs/)**; the frontend is **React + TypeScript**.

A household logs in and picks a profile ("Who's watching?"):

- A **child** profile gets a home screen with only the shows it may watch: within its maturity limit, minus anything a parent has hidden.
- An **adult** profile gets the same kind of home screen **plus a parental-controls section** for each child in the household: a maturity-limit picker and per-show visibility switches.

Both send the **same GraphQL query**. The server answers with an ordered list of typed UI components (`HeroBanner`, `ShowRow`, `RatingLimitSelector`, ...), and the client draws whatever it receives. When a parent changes a setting, the child's next screen reflects it, with no client change.

I built this to learn Java and the Spring/DGS ecosystem properly (coming from TypeScript, Python and Elixir), working through it in phases: environment, data, GraphQL, security, server-driven UI, tests, client. The [roadmap](#roadmap) shows each phase, and [`docs/LEARNING.md`](docs/LEARNING.md) holds my notes on the Java concepts along the way.

> **Status:** backend, tests and web client are working end to end. Remaining work is polish and production packaging (see [Phase 7](#phase-7-polish)).

![Parent hides a show; the child's home screen updates](docs/images/demo.gif)

## Contents

- [How to run this demo](#how-to-run-this-demo)
- [Screenshots](#screenshots)
- [What it demonstrates](#what-it-demonstrates)
- [Architecture](#architecture)
- [How a screen gets rendered](#how-a-screen-gets-rendered)
- [Backend](#backend)
- [Frontend](#frontend)
- [Production image](#production-image)
- [Tests](#tests)
- [Design decisions](#design-decisions)
- [Known limitations](#known-limitations)
- [Roadmap](#roadmap)

## How to run this demo

**You need:**

- **Docker Desktop**, running (or another Docker engine with Compose v2, such as OrbStack, Colima or Rancher Desktop). Allow it at least 4 GB of memory; 6 GB or more is more comfortable.
- **Git**, to clone the repository.
- Ports **5173**, **8080** and **5432** free on your machine.

Java, Node and Postgres are not needed on your machine: each runs in its own container.

**1. Clone and start the stack**

```bash
git clone https://github.com/MixMasterT/spring_boot_dgs_demo.git
cd spring_boot_dgs_demo
docker compose up -d
```

This starts three containers: `db` (Postgres), `api` (Spring Boot + DGS) and `web` (the React app).

**2. Wait for the first start to finish**

The first run downloads Gradle, the Java dependencies and the npm packages, which takes a few minutes. Follow it with:

```bash
docker compose logs -f api
```

The API is ready when the log shows `Started ShowsDgsApplication`. Press `Ctrl-C` to stop following the log; the containers keep running. Later starts reuse the downloads and take seconds.

**3. Open the app**

Go to **http://localhost:5173**, click **Sign in**, and log in with one of the demo accounts (dev seed data only):

| Household | Email | Password | Profiles (PIN) |
|---|---|---|---|
| Rivera | `rivera@example.com` | `rivera-demo` | Maria (1111), Daniel (2222), Sofia (TV-PG), Leo (TV-Y7), Mia (TV-Y) |
| Chen | `chen@example.com` | `chen-demo` | Wei (3333), Lily (TV-14) |

### A two-minute walkthrough

1. Sign in as `rivera@example.com` / `rivera-demo`.
2. Pick **Leo**: a hero picked for him and genre rows with only TV-Y and TV-Y7 shows. Pokémon is missing because a parent hid it.
3. Switch profile (avatar at the top) to **Maria**, PIN `1111`: the same kind of screen plus **Parental controls** for Sofia, Leo and Mia.
4. As Maria, uncheck **Bluey** under Leo, then switch back to Leo: Bluey is gone. Re-check it as Maria to undo.

To explore the API directly, log in at http://localhost:8080/login and you'll land in **GraphiQL**. The same flow works there with `selectProfile`, `screen(name: "home")` and the mutations, which shows that the rules live in the API, not the client.

**4. Stop it**

```bash
docker compose down       # stop everything; the data is kept
docker compose down -v    # stop and wipe the database; it is re-seeded on the next start
```

**Other useful commands**

```bash
docker compose exec api ./gradlew test     # run all backend tests (needs the db container)
docker compose exec web npm run typecheck  # strict TypeScript check of the web app
docker compose restart api                 # pick up Java changes
```

**If something goes wrong**

- *The page shows an error right after starting:* the API is probably still starting. Wait for `Started ShowsDgsApplication`, then reload.
- *"Port is already allocated":* another program is using 5173, 8080 or 5432. Stop it, or change the left-hand port in `compose.yml` (for example `"5174:5173"`).
- *The first start fails partway through a download:* run `docker compose up -d` again; finished downloads are cached.

## Screenshots

![The "Who's watching?" profile picker](docs/images/whos-watching.png)

*"Who's watching?": the Rivera household's five profiles. Adult profiles (Maria, Daniel) are locked with a PIN.*

![Leo's home screen](docs/images/child-home.png)

*Leo's home screen. He is limited to TV-Y7, so every row holds only TV-Y and TV-Y7 shows, and the server sends no parental controls.*

![Maria's home screen with parental controls](docs/images/parent-control.png)

*Maria's home screen, further down: a maturity-limit picker and per-show switches for each child. Pokémon is hidden for Leo, so it's struck through here and missing from his screen.*

## What it demonstrates

- **Schema-first GraphQL with DGS:** queries, mutations, an interface with five implementations, codegen-generated types, a DataLoader, and query tests with `DgsQueryExecutor`.
- **Server-driven UI with typed components:** the component vocabulary is part of the GraphQL schema, not untyped JSON, and both the server (sealed interface + exhaustive `switch`) and the client (a TypeScript mapped type) fail to build if a component type isn't handled.
- **Authorization enforced on the server:** login, profile selection with PINs, adult-only mutations via `@PreAuthorize`, household ownership checks, and catalog filtering in SQL, so a hand-written request can't get around the UI.
- **Modern Java:** records, sealed interfaces, pattern-matching `switch`, text blocks, `Optional` chains.
- **A reproducible environment:** the whole stack runs in Docker Compose. No local Java or Node install is needed.

## Architecture

```mermaid
flowchart LR
    B[Browser] --> V
    subgraph web["web container (Node 24)"]
        V["Vite dev server :5173<br/>serves the React app<br/>proxies /graphql, /login, /logout"]
    end
    subgraph api["api container (Java 21)"]
        S[Spring Security<br/>session + filters] --> D[DGS data fetchers]
        D --> SV[Services<br/>catalog, screens, parental controls]
        SV --> R[JPA repositories]
    end
    DB[("Postgres 18<br/>Flyway migrations + dev seed")]
    V --> S
    R --> DB
```

The browser only ever talks to `localhost:5173`. Vite forwards API paths to Spring, so cookies, `SameSite=Strict` and CSRF behave exactly as they would on a single production server (Phase 7 replaces Vite with nginx for the same job).

| Layer | Choice |
|---|---|
| Language | Java 21 (Eclipse Temurin), TypeScript |
| Backend | Spring Boot 4.0.x, Netflix DGS 11.x, Spring Security, Spring Data JPA |
| Build | Gradle (Kotlin DSL) via the Gradle wrapper; npm + Vite |
| Database | PostgreSQL 18, Flyway migrations |
| Frontend | React 19, Vite, plain `fetch` GraphQL client |
| Runtime | Docker Compose (`db`, `api`, `web`) |

## How a screen gets rendered

Following a child profile (Leo) loading the home screen:

1. **The browser loads the app.** Vite serves `index.html` and the JavaScript bundle, which already contains *every* component the app can draw, including the parent-only ones.
2. **"Who am I?"** `App.tsx` runs the `viewer` query. The session cookie identifies the household; the session also remembers that Leo was selected.
3. **"What's on my screen?"** `HomeScreen.tsx` sends `screen(name: "home")`, the same query an adult sends, with one fragment per component type.
4. **The server decides.** `ScreenService` asks `CatalogService` for the shows Leo may watch (one SQL query: TV-Y and TV-Y7, minus hidden shows), builds a hero and one row per genre, and adds parental controls only for adult profiles. `ScreenMapper` turns those Java records into GraphQL types.
5. **The response is data, not UI.** Each component is JSON with a `__typename` (`"HeroBanner"`, `"ShowRow"`, ...) and its fields. No markup or code crosses the network.
6. **The client draws it.** `registry.tsx` maps each `__typename` to a React component already in the bundle, and passes the JSON in as props. An unknown type (added on the server after this client was built) is skipped instead of crashing the page.

An adult's screen goes through the same steps; the response simply continues with `SectionHeader`, `RatingLimitSelector` and `ShowVisibilityList` components. Those call mutations (`setMaxRating`, `hideShow`, `unhideShow`) and then refetch the screen, which the server rebuilds from the new state.

## Backend

Code lives in `server/`, organized by feature under `com.example.shows`:

| Package | Responsibility | Key classes |
|---|---|---|
| `catalog` | Shows and what a profile may watch | `Show` (entity), `ShowRepository`, `CatalogService`, `MaturityRating` |
| `household` | Accounts (households), profiles, parental controls | `Account`, `Profile`, `ParentalControlsService` |
| `security` | Login, the active profile, who is calling | `SecurityConfig`, `CurrentViewer`, `ViewerContext`, `ProfileSelectionService` |
| `screen` | Server-driven UI: which components a profile gets | `ScreenComponent` (sealed), `ScreenService` |
| `graphql` | The DGS layer: thin data fetchers + mapping | `*DataFetcher`, `HiddenShowsDataLoader`, `GraphQlMapper`, `ScreenMapper` |

How the layers fit together:

- **Schema first.** The API is defined in `src/main/resources/schema/` (`schema.graphqls` for the domain, `ui.graphqls` for the component vocabulary). DGS codegen generates Java types from it on every build; `typeMapping` makes the generated code reuse the domain enums instead of duplicating them.
- **Storage types and API types are separate.** JPA entities never leave the service layer; data fetchers map them to the generated GraphQL types. A database change doesn't silently change the public API, and lazy-loaded relationships can't leak into a response.
- **Thin data fetchers, rules in services.** `@DgsQuery` / `@DgsMutation` methods parse arguments and call a service. Services hold the rules and the `@Transactional` boundaries, so any future entry point (REST, a batch job) gets the same checks.
- **Schema in Flyway, demo data apart.** `db/migration` holds versioned schema migrations that run everywhere; `db/seed` holds a repeatable dev-only seed (26 shows, two households) loaded only by the `dev` Spring profile. Hibernate runs with `ddl-auto=validate`: it checks the entities against the tables and never changes them.
- **N+1 avoided where it shows up.** `Profile.hiddenShows` is resolved through a DGS DataLoader, so listing every profile with its hidden shows takes two SQL statements, not one per profile. A test counts the statements.

Security model:

1. **Login** is Spring Security form login against BCrypt hashes (stored with a `{bcrypt}` prefix so the algorithm can change later). Success creates a server-side session.
2. **"Who's watching?"** `selectProfile` stores the active profile in the session. Adult profiles require their PIN, and selecting a profile issues a new session id (session fixation defense).
3. **Every request** builds a `ViewerContext` (household + active profile) from the security context and the session.
4. **Parental-control mutations** require an adult active profile (`@PreAuthorize("@currentViewer.isAdult()")`) and a child **in the caller's own household**. Anything outside the household is reported as "not found", so ids can't be probed.
5. **Reads are scoped too:** `profiles` returns only your household, and `shows` / `screen` always apply the active profile's limit and hidden shows. The `maxRating` argument can narrow the catalog but never widen it.

## Frontend

Code lives in `web/src/`:

| File | Role |
|---|---|
| `App.tsx` | Three states, all decided by asking the server: not logged in → `SignIn`, no profile → `WhoIsWatching`, otherwise → `HomeScreen` |
| `api.ts` | A small GraphQL client: one JSON `POST` per operation, a `useQuery` hook, 401 → "not logged in" |
| `graphql.ts` | Query and mutation documents, shared fragments, and the TypeScript types of the results |
| `WhoIsWatching.tsx` | Profile picker; asks for a PIN on locked profiles |
| `screen/HomeScreen.tsx` | Fetches `screen("home")` and renders each component in order; contains no role logic |
| `screen/registry.tsx` | `__typename` → React component, with an unknown-type fallback |
| `screen/*.tsx` | One component per GraphQL component type |

Choices worth noting:

- **No GraphQL client library, on purpose.** A plain `fetch` wrapper keeps every request visible while learning. Apollo Client or urql, with GraphQL Code Generator producing the TypeScript types from the schema, is the natural next step (see [known limitations](#known-limitations)).
- **Fragments per component type.** One `screen` query asks for `__typename` and `id` on every component, then `...ShowRowFields`, `...RatingLimitSelectorFields`, and so on; each fragment applies only to its own type.
- **Exhaustive registry.** The registry's TypeScript type requires an entry for every known component type, mirroring the sealed interface on the server.
- **No artwork.** Show tiles are gradients generated from each title; avatars are an emoji on a color, chosen from the profile's `avatarKey`.

## Production image

`docker compose` above is the **development** setup: it compiles and runs the source directly. For deployment, [`server/Dockerfile`](server/Dockerfile) builds a production image of the API in three stages:

| Stage | Base image | What it does |
|---|---|---|
| `build` | `eclipse-temurin:21-jdk` | Runs DGS codegen, compiles, and packages the Spring Boot jar (tests run in CI, not here) |
| `extract` | `eclipse-temurin:21-jre` | Splits the jar into layers with Spring Boot's `jarmode=tools` |
| `runtime` | `eclipse-temurin:21-jre` | The image itself: JRE only, non-root user, one image layer per jar layer |

Libraries and the application's own classes end up in separate image layers, so after a code-only change only a small layer is rebuilt and pushed. No JDK, Gradle or source code ships in the final image.

To build the image and run it on its own, with nothing else running (stop the development stack first with `docker compose down` if it's up, since it uses the same ports):

```bash
# 1. Build the image (a few minutes the first time: Gradle and the dependencies download inside the build)
docker build -t shows-dgs-api server/

# 2. A network and a Postgres for it
docker network create shows-demo
docker run -d --name shows-db --network shows-demo \
  -e POSTGRES_DB=shows -e POSTGRES_USER=dgs -e POSTGRES_PASSWORD=dgs \
  postgres:18-alpine
until docker exec shows-db pg_isready -h localhost -U dgs -d shows; do sleep 1; done

# 3. The API
docker run --rm -p 8080:8080 --network shows-demo \
  -e SPRING_PROFILES_ACTIVE=dev \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://shows-db:5432/shows \
  -e SPRING_DATASOURCE_USERNAME=dgs -e SPRING_DATASOURCE_PASSWORD=dgs \
  shows-dgs-api
```

Once the log shows `Started ShowsDgsApplication` (seconds, since nothing compiles at startup), log in at http://localhost:8080/login and you'll land in GraphiQL. The web app isn't part of this image; it gets its own production image with the nginx item in Phase 7.

`SPRING_PROFILES_ACTIVE=dev` is set only to load the demo seed data; a real deployment would leave it out, and only the schema migrations would run. `Ctrl-C` stops the API. To clean up:

```bash
docker rm -f shows-db && docker network rm shows-demo
```

## Tests

68 tests in three layers:

| Layer | Starts | Examples |
|---|---|---|
| Unit | nothing (plain `new`) | `DomainTests`: rating order, a child's limit, adults rejecting parental controls |
| Integration | Spring + Postgres, no HTTP | `ShowsDataFetcherTests`, `ScreenTests`, `ParentalControlsMutationTests`: real GraphQL queries through `DgsQueryExecutor`, with the caller simulated by a mocked `CurrentViewer` |
| End to end | a real server on a random port | `HttpSecurityTests`: the real login form, session cookies, 401 for anonymous API calls, PIN checks, session-id rotation |

Some tests I'd point to: `HiddenShowsDataLoaderTests` asserts the exact number of SQL statements (the N+1 fix can't silently regress), and `ParentalControlsMutationTests` checks that another household's child is "not found" rather than "forbidden".

## Design decisions

- **Docker-only toolchain.** The API runs `./gradlew bootRun` inside `eclipse-temurin:21-jdk` with the source bind-mounted; Gradle caches, build output and `node_modules` live in named volumes to keep bind-mount I/O low (this was developed on an Intel Mac).
- **Spring Boot 4.0.x, not 4.1.** The DGS starter currently supports Boot `>=4.0.0 <4.1.0`, so the Boot version is pinned to match.
- **Gradle over Maven.** DGS codegen is built for Gradle first, and incremental builds keep rebuilds fast.
- **Postgres + Flyway instead of an in-memory database.** Schema and seed data are versioned, so `down -v` gives a clean, reproducible dataset.
- **Schema and demo data are kept apart.** Schema migrations run in every environment; the demo seed is a dev-only repeatable migration and could never run in production.
- **`profile_type` enum, not an `is_parent` flag.** Any adult can manage the children in their own household, so no parent-to-child link table is needed. Two seeded households make cross-household access testable.
- **Data minimization.** Profiles store a display name, an avatar key and a maturity limit. No date of birth or other personal details: no feature needs them, and children's data is legally sensitive.
- **Login per household, PIN per adult profile.** This mirrors how streaming services handle shared accounts; without the PIN, a child could simply pick a parent's profile.
- **Cross-household access looks like "not found".** Returning "forbidden" would confirm that an id exists.
- **CSRF.** Protection stays on for `/login` and `/logout`. For `/graphql` it's provided by a `SameSite=Strict` session cookie plus JSON-only requests (the same approach as Apollo Server's CSRF prevention), which keeps GraphiQL usable.
- **Relative redirects.** Tomcat sends `Location: /` rather than a full URL, so redirects work unchanged behind a proxy (Vite now, nginx later).
- **UI layout is computed, not stored.** The database holds only the state components display and change (limits, hidden shows). Which components a viewer gets is decided in code on every request.
- **Components are sealed records on the server and an exhaustive registry on the client.** Adding a component type without handling it fails the build on both sides; an older client still skips types it doesn't know.

## Known limitations

- **Tests use the Compose database.** Spring tests run against the `db` container with the dev seed, so `docker compose up db` is required first. CI (Phase 7) would run Postgres as a service container; Testcontainers is another option.
- **Client types are written by hand.** `web/src/graphql.ts` mirrors the schema manually; GraphQL Code Generator would generate it and catch drift at build time.
- **No client cache.** Every mutation refetches the whole screen. That's simple and always correct, but Apollo's normalized cache would update in place.
- **The web app has no production build yet.** The API has a [production image](#production-image), but the web app still runs on the Vite dev server; serving its built files from nginx is the remaining Phase 7 item.
- **Demo data.** Show titles are real, but ratings and genres are approximate.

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
- [x] Demo GIF: parent changes a limit → child's menu updates
- [ ] Production-style multi-stage Dockerfile
- [ ] nginx container: serve the built web app and proxy `/graphql`, `/login`, `/logout` to the API (same origin, like the Vite proxy in development)
- [ ] CI: build and test on push

## Notes

Show titles are used for demo purposes only. No artwork or branding is included; tiles are generated in the client. This is a personal learning project and is not affiliated with Netflix.

## License

Licensed under the [Apache License, Version 2.0](LICENSE).
