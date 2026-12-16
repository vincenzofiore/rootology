# Tests

`./mvnw test` is offline and free: no test calls Claude, Jev or MET Norway. It needs Docker, because
`TestcontainersConfiguration` starts the real databases and a mail catcher.

## Which kind of test

Take the first level that can test the behaviour:

1. **A plain unit test, no Spring**: the default for rules, calculations, parsing and texts. If logic can
   only be tested by starting Spring, that is usually a sign it belongs in a plain class of its own.
2. **One of the shared contexts**: when the database, the wiring or security is the point. Extend
   `notifications.SettableClockContext` (moves time) or `pipeline.PipelineContext` (the agent), or use the
   main one exactly: `@Import(TestcontainersConfiguration.class)` and a bare `@SpringBootTest`. Add no
   properties, mocks or `@TestBean` of the class's own: read a configured value with `@Value` instead.
3. **A context of its own, only with a reason**: a real HTTP port, a property that changes the behaviour
   under test. Write the reason in the class's javadoc. A slice test (`@DataJpaTest`, `@WebMvcTest`) is
   one of these too: it makes its own context, so it is worth it only if it is lighter and shared.

Each new context costs 3-4 s of every build (see the numbers of #174 below).

## A fixed "now" in tests (#192)

Every Spring test gets a fixed `Clock` bean: `TestcontainersConfiguration` defines a `@Primary` bean
returning `TestClock.fixed()`, 15 November 2026, 10:00 in Rome, the same instant `pipeline.PipelineContext`
used to fix. A question that depends on the month therefore gives the same answer any day: no test passes in
the month it was written and fails later.

- To move time, or to ask for the real time, override the bean in the shared base of the group with
  `@TestBean Clock clock` (`SettableClockContext` moves it, `WeatherAlertsTest` fixes a day of its own). A copy in
  each class would be a new context: see "One context per group" below.
- A plain unit test that builds a bean by hand takes `TestClock.fixed()`.
- Build the test's rows and dates from the injected `Clock` (`clock.instant()`, `LocalDate.now(clock)`), never
  from `Instant.now()`: a row written with the real time and read against the fixed clock is a month away.
  A few readers in `src/main` still read the machine's time (the list frozen in `src/test/resources/archunit-store`),
  among them `WeatherService`'s Spring constructor and `HistoryPanel`'s period filter; a test that mixes them
  writes its row with the real time, and says so in a comment.

`ArchitectureTest.testsNeverReadTheRealTime` keeps it that way: no test class calls `Instant.now()`,
`LocalDate.now()`, `Clock.system*()` or `System.currentTimeMillis()`. `LocalDate.now(clock)` and the other forms
that take a `Clock`, and `TestClock`, are the right way. The violations that existed when the rule came in are
frozen with the others, so only a new one fails.

## Code quality gates (#151)

`./mvnw verify` also runs PMD, CPD and JaCoCo, so CI runs them with the tests:

| Tool | What it checks | Where the report is |
|---|---|---|
| PMD | design (GodClass, NcssCount, CyclomaticComplexity, CognitiveComplexity) and the error-prone bug patterns, on `src/main/java` only | `.pleach/reports/static-analysis/pmd.sarif.json`, `pmd.xml` |
| CPD | copy-paste: duplicated blocks of 100 tokens or more | `.pleach/reports/static-analysis/cpd.xml` |
| JaCoCo | line coverage, with a floor on `pipeline`, `facts`, `decision` and `garden` | `target/site/jacoco/index.html`, `jacoco.csv` |

The ruleset is `config/pmd-ruleset.xml`; it says in a comment which error-prone rules are
excluded and why. The violations that existed when the gates were introduced are frozen in
`config/pmd-baseline.properties` (per class and rule) and `config/cpd-baseline.txt` (per
duplicated block): the build fails on a violation that is not in them. The baseline is a
freezer, not a permission slip: **it only shrinks**. When a hotspot is fixed, remove its
entry from the baseline in the same commit — a class that disappears from the report leaves a
line that no longer matches anything, and a rule no longer violated must be dropped so it
cannot come back unnoticed. Never add an entry to make a build pass: fix the code, or open an
issue for the hotspot and leave the build failing until it is agreed.

Coverage minimums live in the `jacoco-maven-plugin` configuration in `pom.xml`, one per module,
set at the value measured when the gate was introduced rounded down to the whole percent: they
can only rise. Measure them as CI does: `./mvnw clean verify` without the `ROOTOLOGY_*` keys in the
environment (`unset -m 'ROOTOLOGY_*'` in zsh). With a TypeSafe key the application context builds the
real Jev client, and without `clean` JaCoCo adds the data of earlier runs (live runs included): both
raise `decision` above what CI measures (about 90–95 % against 87 %). When coverage of a module rises well above its floor, raise the floor in the same
commit.

To reproduce what CI checks without the browsers: `./mvnw verify`, then open the reports above.
`-Dpmd.skip=true -Djacoco.skip=true` skips the gates for a quick local loop; CI never does.

## Pleach: one verify for people and agents (#190)

[Pleach](https://github.com/getpleach/pleach) 0.2.1 runs the same checks for every trigger: format
(Spring Java Format), static analysis (Checkstyle, PMD, CPD), the architecture tests, the other tests
(without `live-api`), secrets (gitleaks) and SAST (semgrep). The slots are in `pleach.json`; the reports
in `.pleach/reports/`, ignored by git.

- `npx @getpleach/cli@0.2.1 verify` runs them all (about 2.5 min, nearly all tests).
- Git hooks, once per clone: `npx @getpleach/cli@0.2.1 install null` (pre-commit and pre-push run `verify`).
- Agents: the Stop hook in `.claude/settings.json` (Claude Code) and the plugin in
  `.agents/plugins/pleach/` (goose) run `verify` when the agent finishes a turn with changes, and make it
  continue while a check fails.
- `npx @getpleach/cli@0.2.1 stats` counts the runs per trigger and the Stop hook blocks; `doctor` checks
  the setup.

`--changed-only` skips `verify` only with no change at all: any change, even to a text file, runs every
slot. CI still runs `./mvnw verify`.

## One set of containers per JVM (#98)

`src/test/java/app/rootology/TestcontainersConfiguration.java` holds Postgres 17, Neo4j and Mailpit as
**static singletons**: they start once, when the first Spring context asks for their addresses, and stay up
until the test JVM exits (Testcontainers' Ryuk removes them after that, also when the JVM is killed). Every
`@SpringBootTest` imports the class, so every context — and there are many, one per distinct configuration —
reuses the same three containers.

Spring builds a context for each distinct test configuration (property sources, bean overrides,
`webEnvironment`). Its context cache keeps up to 32 of them alive (the default `spring.test.context.cache.maxSize`),
so the addresses must stay valid for the whole run. The containers are therefore **not Spring beans**: a bean
of type `Startable` is stopped when its own context closes, and one context that fails to load (a database
not reachable yet) would stop the containers of every other context with it. The addresses reach the
contexts as properties from a `DynamicPropertyRegistrar`.

Do not enable `withReuse()`: it needs a per-user setting and would keep containers after the run.

### One context per group (#174)

Every new context costs 3-4 s, so tests of the same area share one. Two overrides are the same only if they
use the same `@TestBean` factory method and, for by-type mocks, the same field name: a copy in each class is
a new context. So the shared configuration lives in one base class per group, and a new test extends it
instead of declaring its own properties, clock or doubles:

- `notifications.SettableClockContext`: a settable clock (`now`, set by each class in `@BeforeEach`), the scheduled jobs
  once an hour, a mocked `TelegramClient` and a spied `MailService`; for notifications, access and usage.
- `pipeline.PipelineContext`: Embabel's base with no Jev key, a mocked `WeatherService` and spied
  `DomainFilter` and `DecisionLayer`.

Stub a shared mock or spy with `doReturn(...).when(mock).method(...)`, never `when(mock.method())`: on a spy
that form calls the real method, and on any shared double a scheduled job calling it from another thread can
take the stub (Mockito's `WrongTypeOfReturnValue`, seen in CI after #174).

To see which classes make their own context, add `digital.pragmatech.testing:spring-test-profiler` (test
scope, MIT) on a local branch and read `target/spring-test-profiler/latest.html` after a run; it is not kept
in the build.

### Limits

- Telegram: Surefire leaves `ROOTOLOGY_TELEGRAM_BOT_TOKEN` out of the test JVM (#193), so no test long-polls the
  real bot from a shell that has the owner's keys; a blank property would not do, the environment wins.
- Neo4j: `server.memory.heap.initial_size=256m`, `server.memory.heap.max_size=512m`,
  `server.memory.pagecache.size=128m`. Without a cap its JVM takes a quarter of the (unlimited) container
  memory, and long runs used to end with Neo4j OOMKilled or unreachable (#68).
- Postgres: `max_connections=300`, and `spring.datasource.hikari.maximum-pool-size=4` (with
  `minimum-idle=0`) in `src/test/resources/config/application.properties`. Every cached context keeps its
  own pool: the default pool of 10 over the 9 contexts is more than Postgres' default of 100.

## Isolation: the data is shared now

The containers are shared, so the rows, the graph and the mailbox of one test class are visible to the next.
Classes run sequentially in one JVM, so there is no race, but nothing is empty by accident any more.

Rules for a new test:

- **Unique logins per test class.** Rows are keyed by login (`spaces.signedIn`, notifications, roles, usage,
  invitation limits). A login another class also uses brings its spaces, its notifications and its email
  preference along. Prefix the logins with something of the class (`n-rita` in `NotificationServiceTest`).
- **Never count a whole table.** Count rows for the identities the test made:
  `where subject = ...`, `where recipient = ...`, or a helper that speaks only about its own logins.
- **Mailpit: filter by recipient.** `messageTo("x@example.org")` searches `to:"x@example.org"`; the mailbox
  holds every email of the run. Give the address of the test, and make it unique with the login.
- **The digest counts the whole outbox.** `NotificationService.digest()` words every notification that waits,
  whoever made it: a test that asserts how many digests went out deletes the outbox first
  (`NotificationServiceTest.emptyTheOutbox`). Same for the daily caps (`AccessRequestServiceTest`,
  `AccessNotificationsTest` delete the access requests they would count).
- **The graph is rebuilt at every context start** (`FactGraphLoader`): the curated knowledge comes back, and
  space-scoped facts of other classes disappear with it. An **approved global** proposal, instead, is written
  into the graph again and is visible to everyone: give a global proposal a name no other test uses
  (`pomodorino di ada` in `PrivacyTest`), or it will be resolved by name in another class.
- **Ask for the personal space, not the first one.** A login can belong to spaces other classes made:
  `spaces.spacesOf(login).getFirst()` may return a shared space where that login is a guest
  use `TestSpaces.personal(spaces, login)`. The order of the test classes differs between macOS and the CI
  runner, so a test that only passes locally may fail in CI.
- **Wait for the Vaadin dev server.** A test that reads a Vaadin page over HTTP may get Vaadin's waiting page
  while the dev server starts (`PublicSeoTest.page` retries until it is gone).

If a test needs an empty database, it says so and empties what it counts; it does not rely on the order of
the classes.

**Order is never part of a test.** A test depends only on what it made itself, never on what another test did,
on the order of the classes, or on the order of the methods inside a class (the command
below shuffles both): a login two methods share can carry the first one's gardens into the second, so give them
separate logins or assert only on that test's own rows.

**Emptying a whole table is the exception, never the rule.** Four classes do it on purpose, because what they
check works on the whole table: `NotificationServiceTest` and `DigestFailureTest` delete the outbox (the digest
words every waiting notification), `AccessRequestServiceTest` and `AccessNotificationsTest` delete the access
requests (the daily cap counts them all). The classes run one at a time, so the table is only theirs while they
run.

**`@Transactional` on a test is not a general answer.** It is fine for a plain repository test, where the
rollback undoes exactly what the test wrote. It hides the rest of the app: an after-commit listener never runs,
another thread uses its own transaction and commits, and Neo4j and the mocks are not rolled back at all. A test
that goes through a service, an event or a job uses a unique login instead, as above.

The whole suite in another order, classes and methods, with the same seed for both:

```
./mvnw test -Dsurefire.runOrder=random -Dsurefire.runOrder.random.seed=<n> '-Djunit.jupiter.testmethod.order.default=org.junit.jupiter.api.MethodOrderer$Random' -Djunit.jupiter.execution.order.random.seed=<n>
```

## Numbers (#98, macOS, Docker Desktop, one suite at a time)

| | Before | After |
|---|---|---|
| Spring contexts in one run | 17 (16 loaded, 1 failed) | 17 |
| Test containers at peak | 46 | 3 (+ Ryuk) |
| `./mvnw clean test` wall clock | 523 s, with one Postgres connection error (#68) | 113-120 s, no error |
| Tests | 502 run, 1 error | 549 run, 0 failures |

Three consecutive runs after the change, alone on the machine:

| Run | Tests | Failures | Errors | Wall clock | Containers at peak |
|---|---|---|---|---|---|
| 1 | 549 | 0 | 0 | 120 s | 3 (+ Ryuk) |
| 2 | 549 | 0 | 0 | 113 s | 3 (+ Ryuk) |
| 3 | 549 | 0 | 0 | 115 s | 3 (+ Ryuk) |

The contexts did not change: 6 of them come from the pipeline tests on Embabel's
`EmbabelMockitoIntegrationTest`, each with its own bean overrides, and the rest from property sources that
each class really needs (a fixed `Clock`, a mocked weather service or Telegram client, MockMvc, a random
port, the invitation and usage limits). The containers did: one set instead of one per context is what
removed the time and the out-of-memory failures.

## Numbers (#174, macOS, Docker Desktop, `./mvnw clean verify`)

| | Before | Notifications and pipeline grouped | Access, usage and properties too |
|---|---|---|---|
| Spring contexts | 24 | 15 | 9 |
| Time creating them | 128 s | 89 s | 67 s |
| Wall clock | 215 s | 165 s | 145 s |
| Tests | 921, 0 failures | 921, 0 failures | 921, 0 failures |

The 9 left: the main one, `SettableClockContext`, `PipelineContext`, `WeatherAlertsTest` (a zero grouping
window), `GoldenQuestionsTest` (the quality suite), the random port of `PublicSeoTest` and
`LoggedOutPageTest`, `SecurityTest` (MockMvc), `ContextResolverTest` and `WeatherServiceTest` (a mock each).

## Parallel execution (#199, macOS, Docker Desktop, `./mvnw test`, one JVM, 4 threads)

Evaluated and not adopted: the classes run one at a time.

| | Wall clock | Result |
|---|---|---|
| Sequential (one run) | 116 s | 949 tests, 0 failures |
| Classes concurrent | 93-102 s (mean 96 s over 10 runs) | never 5 green runs in a row, even with `@ResourceLock` on the conflicts found |
| Methods concurrent (one run) | 107 s | 40 failures and errors |
| Both concurrent (one run) | 100 s | 19 failures and errors |

The classes share logins, whole-table cleanups, a static clock and the graph, so each lock uncovered the next
conflict. Only the 82 classes without Spring in parallel would save less than 10 s. More JVMs (`forkCount`)
were not measured: each would start its own contexts and containers. To try again, make the tests independent
of each other first.
