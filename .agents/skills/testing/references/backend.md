# Backend testing (Java)

## Layout and commands

| Suite | Source set | Command | Notes |
|---|---|---|---|
| Unit | `src/test/java` | `./gradlew test` | JUnit Jupiter, AssertJ, Mockito, ArchUnit. Random order, parallel. |
| Integration | `src/integrationTest/java` | `./gradlew integrationTest` | Spring Boot test support, Testcontainers PostgreSQL. Random order, sequential. Requires Docker. |
| Coverage | – | `./gradlew jacocoTestReport` | Merged report in `build/reports/jacoco/test/`. |
| Mutation | – | `./gradlew pitest` | PIT on unit tests; report in `build/reports/pitest/`. |

`./gradlew build` runs formatting checks, Error Prone with NullAway, both test
suites and packaging.

## Shared test code

`src/fixtures/java` and `src/fixtures/resources` belong to both test suites:
synthetic API responses (`coc/*.json`, read with `Fixtures.read`), a
`MutableClock` and `TestProperties` with the collector defaults. Put helpers
there only if both suites need them.

## Unit tests

- Instantiate the unit with `new` and pass collaborators through the
  constructor. Never start a Spring context in a unit test.
- Use AssertJ (`assertThat(...)`) for fluent, descriptive assertions.
- Name test classes `<Unit>Test`.
- Unit tests run concurrently: do not use static mutable state. If a test truly
  needs isolation from parallel execution, mark it with
  `@Execution(ExecutionMode.SAME_THREAD)` and explain why.

## Integration tests

- Name test classes `<Subject>IT` and import `TestcontainersConfiguration` to
  get a PostgreSQL 19 container wired through `@ServiceConnection`.
- Use the narrowest Spring test slice that covers the behavior (`@JooqTest`,
  `@WebMvcTest`) and `@SpringBootTest` only for end-to-end wiring.
- Migrations run on an empty database for every test context; a test never
  depends on data created by another test class. Clean up data created by a
  test, or run it in a transaction that is rolled back.
- Use `MockMvcTester` with AssertJ for HTTP assertions.

## Module boundaries

The backend is a Spring Modulith application. Every direct subpackage of
`app.clanstats` (`clans`, `collector`, `clangames`, `wars`, `api`) is a module;
types directly in the module package are its public interface, subpackages
such as `internal` are private. `package-info.java` declares the modules a
module may depend on. `ModularityTest` (unit test suite) fails on access to
another module's internal types, on undeclared dependencies and on cycles.

- Put implementation classes in a subpackage and expose only what other
  modules need.
- To use another module, add it to `allowedDependencies` only if the
  dependency matches [architecture](../../../../docs/architecture.md#backend-modules);
  prefer publishing an event over calling another module.
- Cross-module events are stored in the event publication registry
  (`event_publication` table) until their listeners complete. Listeners use
  `@ApplicationModuleListener`, run asynchronously after the publishing
  transaction commits and must be idempotent, because an event is delivered
  again after a restart if its listener did not complete.
- Test a listener's behavior in a unit test by calling the listener method;
  test delivery through the registry in an integration test and wait for the
  asynchronous result with Awaitility.

## Management port and logs in tests

Actuator endpoints (health, liveness, readiness, Prometheus) are only served on
the management port. Integration tests that call them start the application
with `webEnvironment = RANDOM_PORT` and `management.server.port=0` and read the
ports with `@LocalServerPort` and `@LocalManagementPort`. Logs are JSON; use
`OutputCaptureExtension` to assert log content, for example the
`correlationId` field.

When a test starts the application itself (`SpringApplicationBuilder`, for
example to simulate a restart), pass settings as command line arguments
(`--spring.datasource.url=...`): default properties have a lower precedence
than `application.yaml`.

## Architecture rules

`ArchitectureTest` enforces rules that keep the code testable:

- current time only through an injected `Clock`
- no `System.out`/`System.err`, no `java.util.logging`
- constructor injection only

Add a rule when a recurring review comment can be checked automatically.

## Null safety

Packages are `@NullMarked` (JSpecify); NullAway fails the build on possible
null dereferences. Mark parameters, fields and return values that may be null
with `@Nullable`. Tests follow the same rules.
