# Learning as I go

### Java Build Tools
Maven and Gradle are the standard Java build tools. They fill the role of Mix for Elixir, or Bundler + Rake for Ruby (and npm or pip + scripts elsewhere).
Both handle dependencies plus compiling, testing, and packaging Java code. The JDK alone only gives you `javac` (compile) and `java` (run). There is no built-in package manager.

- **Maven:** XML config (`pom.xml`) and a fixed lifecycle of phases (`compile → test → package → install → deploy`). Predictable but rigid.
- **Gradle:** the build script is code (`build.gradle.kts` in Kotlin). It builds a graph of tasks and runs only what's needed. More flexible, and harder to understand when it misbehaves.
- **Why Gradle is faster:** *incremental builds*. If a task's inputs and outputs haven't changed, Gradle skips it (`UP-TO-DATE`). It also keeps a long-lived background process (daemon) and can cache task outputs. Both tools cache downloads, so the speed difference comes from the build steps.

### Dependencies come precompiled
- Libraries are downloaded from **Maven Central** as `.jar` files, zip archives of compiled bytecode (`.class` files). You almost never build a dependency from source. Unlike some npm/pip packages that compile native code on install (node-gyp, C extensions), a jar is platform-independent and runs on any JVM.
- `javac` compiles `.java` → `.class`, and the JVM runs bytecode. Node and Python run source directly, with no separate compile step.
- To compile and run, Java needs the **classpath**: the list of every jar your code uses. Building that list by hand is impractical, which is the main reason build tools exist.
- **Transitive dependencies:** asking for DGS pulls in graphql-java, Spring, Jackson, and so on, about 150 jars. The build tool resolves the whole tree and picks one version of each library.
- Libraries are named by coordinates **`group:artifact:version`**, for example `com.netflix.graphql.dgs:dgs-starter:11.1.0`. The group is a reverse domain name, which avoids name collisions.
- Downloads go to a **shared cache in the home folder** (`~/.gradle/caches`, `~/.m2/repository`), not a per-project `node_modules`.
- **No lockfile by default.** You declare exact versions, not ranges like `^1.2.3`. Gradle can lock versions if you opt in.
- **Dependency configurations** (Gradle):
  - `implementation`: compile and run with it (a normal dependency).
  - `runtimeOnly`: only needed when running, e.g. the Postgres driver, since my code never imports it.
  - `testImplementation`: tests only (like an npm devDependency).

### BOM -- Bill of Materials
This is a published list of library versions that are known to work together.
It's a build-tool convention that started in Maven, not something Java itself does. Importing a BOM *aligns* versions: you can leave the version off any library the BOM covers, and you get the tested combination.
- In this project, `mavenBom("...graphql-dgs-platform-dependencies:11.1.0")` aligns all DGS modules, and the Spring Boot plugin does the same for all of Spring. That's why most lines in `dependencies {}` have no version.
- Gradle's built-in equivalent is `implementation(platform("..."))`.
- A BOM doesn't *validate* anything, and libraries it doesn't cover can still conflict. When two libraries want different versions of a third, **Gradle picks the highest** and **Maven picks the one nearest the project** in the dependency tree. `./gradlew dependencies` shows the resolved tree.

### The Gradle wrapper (`gradlew`)
- A small script plus `gradle/wrapper/gradle-wrapper.properties`, which names an exact Gradle version (9.9.2 here).
- `./gradlew <task>` downloads that version if it's missing, then runs it. Nobody installs Gradle globally, and everyone builds with the same version, like `.nvmrc` and `npx` combined.
- Commit `gradlew`, `gradlew.bat`, and `gradle/wrapper/`.

### Bootstrapping is finicky: versions have to line up
Getting a Java project started means several independently versioned pieces must agree: **JDK ↔ Spring Boot ↔ framework (DGS) ↔ build plugins ↔ Gradle**. Things that came up on day one:
- Spring Initializr offers Netflix DGS only for Spring Boot `>=4.0.0 <4.1.0`. Its default was a newer Boot (4.1), so I had to pin `bootVersion` to the latest 4.0.x (4.0.10).
- DGS 11.x requires Spring Boot 4. DGS 10.x is the line for Spring Boot 3. Most blog posts and Stack Overflow answers are still written for Boot 3, so copied code may not compile.
- The DGS getting-started page names the starter `dgs-starter`, but Initializr generated `graphql-dgs-spring-graphql-starter`. Docs, generators, and versions drift apart.
- `java { toolchain { languageVersion = 21 } }` makes Gradle require JDK 21. A mismatched JDK fails the build. Running in an `eclipse-temurin:21-jdk` container avoids that.
- Not Java-specific, but the same lesson: the Postgres 18 Docker image moved its data path to `/var/lib/postgresql`, so older compose examples quietly lose data.

The Java ecosystem moves in coordinated "generations" (Spring Boot 3 → 4, `javax` → `jakarta` packages). Libraries pin to a generation, so the safest start is a generator (Initializr) plus a BOM, not hand-picked versions.

### The first build is slow, and very different from Express or FastAPI
With Node/Express or Python/FastAPI, it's `npm install` / `pip install` and then the interpreter runs your source immediately. The first Java start does much more:
1. The wrapper downloads Gradle itself (~150 MB).
2. Gradle resolves and downloads the full transitive dependency tree, a few hundred MB for Spring Boot + JPA + DGS.
3. Tasks run in order: `generateJava` (DGS codegen from the schema) → `compileJava` → `processResources` → `bootRun`.
4. The JVM starts, and Spring scans the classpath, runs auto-configuration, connects to the database, and wires everything together.

In Docker, Gradle hides its progress bar, so steps 1–2 can look like a hang. Use `--console=plain` to see task lines, and watch `docker stats` or the cache size to confirm it's working.
After the first run, everything is cached and builds are incremental, so restarts take seconds, not minutes. The slow part is a one-time cost, and it's why the Gradle cache gets its own Docker volume.

### Spring Boot conventions
- **Starters** (`spring-boot-starter-*`) are curated bundles of dependencies, with no code of their own.
- **Auto-configuration:** Spring sees a library on the classpath plus some config and sets it up. Setting `SPRING_DATASOURCE_URL` and friends in `compose.yml` is enough to get a working database connection and a Flyway run, without writing any setup code.
- **Environment variables map to properties:** `SPRING_DATASOURCE_URL` ↔ `spring.datasource.url`.

### Project layout
- `src/main/java` (code), `src/main/resources` (config, GraphQL schema, SQL migrations), `src/test/java` (tests). This convention came from Maven and Gradle kept it.
- The package must match the folder: `package com.example.shows;` lives in `com/example/shows/`. Java enforces this, unlike JS or Python.

### JPA entities
- **JPA (Jakarta Persistence API)** is a *specification* for mapping Java classes to database tables, Java's ORM standard. **Hibernate** is the implementation that generates the SQL. **Spring Data JPA** adds generated repositories on top.
- An **entity** is a class annotated `@Entity`: one instance is one row, fields are columns (`@Id`, `@Column`, `@Enumerated`), and relationships use `@ManyToOne` / `@ManyToMany`. It's the counterpart of an Ecto schema, a SQLAlchemy model, or a Prisma model.
- **Repositories are interfaces:** `interface ShowRepository extends JpaRepository<Show, Long>`. Spring writes the implementation and derives queries from method names, e.g. `findByRatingIn(...)`.
- **Entities can't be records.** JPA needs a no-arg constructor and a non-final, mutable class. Use records for read-only data and DTOs instead.
- **Dirty checking:** inside a `@Transactional` method, changing a field on a loaded entity is saved automatically when the transaction commits, with no `save()` call. That's the opposite of Ecto's explicit changesets.
- **Lazy loading:** collections load on first access. Watch for `LazyInitializationException` (accessed after the transaction closed) and **N+1 queries** (one query per row in a loop; DGS DataLoaders fix this).
- **Flyway owns the schema here.** `spring.jpa.hibernate.ddl-auto=validate` makes Hibernate check that entities match the tables at startup, without ever changing them.
- Keep **entities (storage)** separate from **GraphQL types (API)**, and map between them in the data fetchers.

### Flyway (database migrations)
Flyway versions the database schema as numbered SQL files in `src/main/resources/db/migration/`, named `V<version>__<description>.sql` (two underscores), e.g. `V1__create_show.sql`. It's the counterpart of Ecto migrations or Alembic. Spring Boot auto-runs pending migrations at startup, **before** Hibernate starts, and records each one with a checksum in the `flyway_schema_history` table. **Never edit a migration that has already run**: Flyway detects the checksum mismatch and refuses to start, so changes always go in a new `V<n+1>` file. `R__` files are repeatable migrations that rerun whenever their contents change, useful for views and functions. In Spring Boot 4 you need `spring-boot-starter-flyway` plus a database module (`flyway-database-postgresql`). Flyway owns the schema, and `spring.jpa.hibernate.ddl-auto=validate` only makes Hibernate check it. To see what has actually been applied to a database:

```sql
select * from flyway_schema_history order by installed_rank;
```

(In this project: `docker compose exec db psql -U dgs -d shows -c "select * from flyway_schema_history order by installed_rank;"`)

### Serving the frontend from Spring Boot
Spring Boot serves any files under `src/main/resources/static/` (also `public/`) at the root URL, with no code needed: `static/index.html` becomes `/`, `static/assets/app.js` becomes `/assets/app.js`. To ship a React/Vite app this way, the build runs `npm run build` and copies `web/dist/` into `static/` before Gradle packages the jar (a Gradle task, or a plugin like the Node Gradle plugin, can do both), so one `bootJar` contains the API and the frontend. Spring Security must allow the static paths without login, and a single-page app with client-side routes needs a fallback that returns `index.html` for unknown paths. Vite puts a content hash in asset file names (`app-3f9a1c.js`), so assets can be cached for a long time while `index.html` stays uncached; with a CDN such as CloudFront in front, almost every asset request is served from the CDN and rarely reaches the JVM.
- **Pros:** one artifact to build, version and deploy; frontend and API are on the same origin, so no CORS setup and session cookies just work; the API and the UI that uses it can never be out of sync; production looks like local development.
- **Cons:** frontend and backend always ship together (a CSS fix means redeploying the API); the Java build now depends on Node; without a CDN, the JVM spends work on static files; frontend and backend can't be scaled or rolled back separately.
