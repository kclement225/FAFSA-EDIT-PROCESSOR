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

## Authentication

The assignment does not ask for authentication, so it is **optional and off by default**. A reviewer can
run the service with no setup. The code and tests are in place so it can be switched on with two
environment variables.

**In a real deployment this would be turned on.** The service handles SSNs and income, so
unauthenticated access to `/api` or to the metrics is not acceptable outside a local run.

| Aspect | Decision |
|---|---|
| Mechanism | Shared secret in an `X-API-Key` header, checked by a small servlet filter that exists only when `fafsa.security.enabled=true`. |
| Why not Spring Security | Its auto-configuration locks down every endpoint by default, which is awkward to make truly optional. A conditional filter changes nothing when off, and is under 80 lines to review. For production I would use Spring Security. |
| Deny by default | Every path needs the key except `/actuator/health` (load balancer probe). A new endpoint is protected without anyone updating a list. Metrics also need the key. |
| Key handling | Read from `FAFSA_API_KEY`, never from a committed file. Startup fails if auth is enabled without a key. Compared in constant time (both values hashed first so length does not leak). Never logged or echoed. The properties class redacts it in `toString`. |
| Failure response | `401` RFC 7807 problem JSON with `WWW-Authenticate: ApiKey`. The submitted key is not echoed. Rejections are logged with method and path only, and carry the request id. |

**Limits of this approach, and what production would use instead:**

- One shared secret has no identity, expiry or scopes. Production would use OAuth2/JWT (client credentials
  between services) with an identity provider, or at least one key per client so a key can be revoked alone.
- Keys need a rotation process and a secret store (for example AWS Secrets Manager or Vault), not a plain environment variable.
- TLS must terminate in front of the service. An API key over plain HTTP can be read in transit.
- Add rate limiting and failed-attempt alerting at the gateway. The log line for each rejection is the hook.
- Actuator endpoints belong on a separate management port, not reachable from the public network.

## Continuous integration

GitHub Actions runs `mvn clean verify` on every push and pull request to `main`. That compiles, runs all tests
and applies the JaCoCo gate (90% line and branch), so a change that lowers coverage fails the build. The
coverage report is kept as an artifact for 14 days.

- **Least privilege:** the workflow has `contents: read` and no secrets. Nothing is published or deployed.
- **Test summary on the run page.** `.github/scripts/test-summary.py` reads the Surefire and JaCoCo XML that Maven
  already writes and posts passed/failed/skipped counts, failing tests and line/branch coverage to the run's
  summary. It uses only the Python standard library. I chose a 100-line script over a third-party reporting action
  to avoid adding third-party code to the pipeline, and so the workflow needs no extra permissions. It runs even
  when the build fails, and says so when no reports exist.
- **Dependabot** opens weekly update PRs for Maven dependencies and for the GitHub Actions themselves.
- **Major framework upgrades are not automatic.** On the first run, Dependabot proposed Spring Boot 3.3.5 to
  4.2.0 and the build failed, because Boot 4 moved the test auto-configuration classes the tests import.
  CI did its job by catching it. The upgrade is a migration, not a version bump, so Dependabot is told to ignore
  major updates of the Boot parent. Minor and patch updates, plugins and Actions still get PRs.
- **Actions are pinned to major version tags** (for example `actions/checkout@v4`), which Dependabot keeps
  current. Pinning to full commit SHAs is stronger against a compromised tag, and would be the next hardening step.
- **Not included:** a dependency vulnerability scan (OWASP Dependency-Check or GitHub dependency review),
  container image build and scan, and deployment. They are next steps for a real pipeline.
- The workflow was checked for syntax and the same command was run from a clean clone. The first run on GitHub
  happens after the repository is pushed.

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

## Rule changes during the year

The assignment says rules may be added or modified during the year. Three kinds of change are handled differently.

| Change | How | Needs a deploy? |
|---|---|---|
| Turn a rule off, or move it between ERROR and WARNING | Edit `fafsa.edits.rules.<id>` in configuration | No code change. Takes effect on restart (no hot reload is built). |
| Change a rule's logic or threshold (e.g. minimum age) | Edit the rule class and its tests, review, release | Yes |
| Add a rule | Add one `EditRule` class and its tests. The engine finds it automatically. | Yes |

**Why logic lives in code, not in a database.** Edits decide what feedback an applicant sees about
their financial aid application, so a change must be reviewed, tested and traceable. Code in git gives
all three: a pull request, a test suite that must pass, and a commit that says who changed what and
when. It also keeps the rules consistent ("all rules must be applied consistently"). Every instance of
a given release applies the same rules, and there is no window where one node has an edited rule and
another does not. A database-backed rule set would need its own approval workflow, versioning and
audit log to match that, and would let a bad rule reach production without a test run.

**Why severity and enablement are in configuration.** These are the changes most likely to be needed in a
hurry. If a rule produces false failures after a release, operations can disable it or downgrade it to
WARNING without waiting for a code fix. The `fafsa_rule_failures_total` metric shows a spike in
failures for a specific rule soon after a change, which is the signal to do this.

**What is not built, and how I would build it.**

1. **Effective dates.** A rule changed in March must not change how an application evaluated in
   January is understood. The request would carry an award year. Each rule would declare the award years it
   applies to, and the engine would skip rules that are not in effect. A changed rule keeps its id
   and gets a new version with its own effective range, so old behavior stays reproducible.
2. **Rule set version in the response.** Each report would include the application version (git
   commit) that produced it, so any past result can be explained and reproduced.
3. **Hot reload of configuration** (Spring Cloud Config or a refresh endpoint), if restarts become a problem.
4. **Data-driven rules, if non-developers must author them.** `EditRule` is the extension point. A rule
   type that reads its definition from a versioned, approved store could implement it without changing
   the engine. I would not start there. A DSL needs its own validation and testing, and the 7 rules here
   are simple and conditional.

**Trade-off in one line:** the design favors correctness and traceability over change speed. For a
service whose output affects aid applicants, that is the right default, and the config switch covers
the urgent cases.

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

- Authentication is optional and off by default (see Authentication). There is no rate limiting.
- Rules are not versioned by year. A real system would need an award-year parameter on the request and
  rule effective dates.
- Rule logic changes require a deploy. Effective dates by award year and a rule-set version in the response are not built (see "Rule changes during the year").
- Cross-field plausibility checks (income vs. household size) and SSA SSN pattern checks are not included.
- Logs are plain text with a request id, not JSON. A production deployment would add a JSON encoder.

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
