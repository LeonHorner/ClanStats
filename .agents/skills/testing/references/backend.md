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
