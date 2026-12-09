# Design Decisions

## Stack

Java 17, Spring Boot 3.3, Maven. This matches the team's Java/Spring stack. JaCoCo enforces the 90%
line and branch coverage target in `mvn verify`.

## Rule representation: one class per rule, configured by YAML

Each rule is a stateless Spring `@Component` implementing `EditRule`. `application.yml` can disable a rule
or override its severity.

Alternatives considered:

| Option | Why not (for now) |
|---|---|
| Rules as pure config or a DSL (e.g. JSON conditions, SpEL, Drools) | Conditional logic such as "married implies spouse info" gets awkward in a DSL. A DSL needs its own validation and test tooling. Too much for the scope. |
| Rules in a database | Lets non-developers change rules, but needs an admin UI, audit trail and versioning. |

Trade-off: changing rule logic needs a deploy. Severity and enablement do not. Since FAFSA rules change
on an annual cycle and a wrong rule affects applicants' aid, a code-reviewed and tested change is a
reasonable control. The `EditRule` interface is the seam: a database- or DSL-backed rule could implement
it later without changing the engine.

## Applying rules

- **Collect all errors.** Every enabled rule runs. Users fix everything in one pass instead of one error per submit.
- **No ordering between rules.** Rules are independent and cannot see each other's results, so there is
  no order to get wrong and rules can run in parallel. Output is sorted by rule id for stable responses.
- **Conflicts.** With independent rules, a contradiction can't silently change an outcome. Each rule
  states its own finding. Where two rules could double-report the same fact, ownership is split:
  EDIT-002 owns SSN syntax (including spouse SSN) and EDIT-007 only checks that the spouse SSN is present.
- **Conditional rules** report `SKIPPED` with a reason, not `PASSED`, so a client can tell "checked and fine" from "did not apply".
- **Required fields.** A missing required field (e.g. no date of birth) is reported as a failed rule with
  a message, so the user sees "DOB is required" rather than a bare 400. A 400 is for input that can't be parsed.
- **A crashing rule never passes silently.** The engine catches the exception, logs it, and reports the
  rule as `ERRORED`. Overall status becomes `INCOMPLETE` (unless a real failure already makes it `INVALID`).

## Severity

Two levels: `ERROR` (makes the application `INVALID`) and `WARNING` (advisory, `VALID_WITH_WARNINGS`). All 7
required rules default to ERROR because each describes data that is wrong or missing. WARNING is supported
and tested but unused by default. It is meant for soft checks, such as implausibly high income, and can be
applied to any rule via config.

## Specific rule decisions

| Topic | Decision |
|---|---|
| Age | Calendar age on the request date, from an injectable `Clock` so tests are deterministic. Exactly 14 today passes. A future DOB gets its own message instead of "too young". |
| SSN | 9 digits, with `AAA-GG-SSSS` dashes tolerated. The SSA's reserved-number rules (000, 666, 9xx area numbers) are **not** applied. The assignment only asks for format, and these are a possible extension, best as a WARNING. |
| Spouse info | Present means first name, last name and SSN are non-blank. Each missing item is its own violation with its own field path. |
| Income | Zero is valid. A null value is "missing", not negative. EDIT-004 is skipped when there is no income at all. |
| Household | Also requires household >= 1 and college >= 0, since the college <= household comparison is meaningless otherwise. |
| States | 50 states, DC, territories (PR, GU, VI, AS, MP) and freely associated states (MH, FM, PW), case-insensitive. |
| Independent student with parent income supplied | Accepted. The data is superfluous, not wrong. |
| Dependency or marital status missing | Reported by EDIT-003 / EDIT-007 as required fields. |

## API

- **200 for a completed validation, even when invalid.** The request succeeded and the result is the
  resource. 4xx is reserved for requests the service could not process. (422 is a defensible alternative.)
- **400** uses RFC 7807 `ProblemDetail`. The message never echoes the offending input, because it may be PII.
- Enum values are case-insensitive (`dependent` and `DEPENDENT`).
- Versioned path `/api/v1/validations`.

## PII

SSNs are never logged (the controller logs only status and counts), never echoed in error messages
(tested), and the response contains no application data, only field paths and messages.

## Performance

Validation is CPU-only, in memory, with no I/O. Rules are stateless singletons, so the engine is
thread-safe and scales with request threads. 7 rules per application cost microseconds.

The batch endpoint validates applications in parallel with `IntStream.parallel()` on the common
fork-join pool, and keeps input order. Trade-offs:

- A parallel stream is the least code for CPU-bound work with no blocking calls. A dedicated, bounded
  executor would isolate batch load from other work in the JVM, and is the next step if batches are
  large or concurrent.
- Batch size is capped (default 1000, configurable) so one request cannot hold a large amount of memory.
  Bigger volumes should use several requests, or a queue-based pipeline (not built).
- Each application is evaluated independently, so one bad application never affects another.

Not measured: I did not run a load test. The claim above is from the design (no I/O, no shared state), not benchmarks.

## Observability

- **Metrics** (Micrometer, Prometheus format): applications by overall status, failures by rule and
  severity, crashed rules, and a duration histogram. Tags are rule ids and statuses only, never
  application data, so cardinality is bounded and no PII is exported. A rise in `fafsa_rule_errors_total`
  means a rule is crashing and should alert.
- **Logging:** one summary line per request (status and counts). An `X-Request-Id` is generated or
  accepted (only if short and alphanumeric, to prevent log injection) and added to every log line.
- **Actuator exposure** is limited to health, info, metrics and prometheus.

## Extensibility

Adding a rule means adding one `@Component` class and its test. The engine discovers it, orders it by id,
and applies the YAML config. The engine rejects duplicate rule ids at startup.

## Testing

- **Rules:** unit tests per rule, including boundaries (turning 14 today vs. one day short).
- **Engine:** tests with stub rules for status aggregation, ordering, config, crash handling and the clock.
- **API:** `@SpringBootTest` + MockMvc using the two sample applications from the assignment and the 400 paths.
- **Batch and operations:** service tests for ordering (500 applications), counts and limits, API tests for
  each 400 path, metrics tests with an in-memory registry, and endpoint tests for health, prometheus and request ids.
- JaCoCo gate at 90% line and branch. Current: about 99% line, 98% branch.

## Known limitations and next steps

- No authentication or rate limiting. This is a take-home service, so it would sit behind a gateway.
- Rules are not versioned by year. A real system would need an award-year parameter on the request and
  rule effective dates.
- Rule changes require a deploy.
- Cross-field plausibility checks (income vs. household size) and SSA SSN pattern checks are not included.
- Logs are plain text with a request id, not JSON. A production deployment would add a JSON encoder.
- No authentication on the actuator endpoints. They would be bound to a management port or protected at the gateway.

## Git history

Commits are paired: a `test(red)` commit adds failing tests (checked: the build fails), then a
`feat(green)` commit adds the implementation (checked: all tests pass). The engine, the seven rules and
the endpoint each follow this pattern. The first version of the code was written together with its tests
and then split into this test-first sequence, so the history shows the order of the tests and
implementation, not the exact order I typed them. Work added after this point (batch endpoint, metrics) is
committed test-first as it is written.

Features are developed on `feature/*` branches and merged into `main` with `--no-ff`, so each merge commit
groups one feature's red/green pairs. The core feature was moved onto its branch after it was written,
for the same reason as above: it reflects the structure, not the original typing order.
