# FAFSA Edit Rule Processor

[![CI](https://github.com/kclement225/FAFSA-EDIT-PROCESSOR/actions/workflows/ci.yml/badge.svg)](https://github.com/kclement225/FAFSA-EDIT-PROCESSOR/actions/workflows/ci.yml)

A Spring Boot service that applies validation rules ("edits") to a FAFSA application and returns a
per-rule report: what passed, what failed, why, and how to fix it.

Design reasoning and trade-offs are in [DECISIONS.md](DECISIONS.md).

## Requirements

- Java 17+
- Maven 3.9+ (no wrapper is committed; any recent Maven works)

## Build, test, run

```bash
mvn clean verify          # compile, run all tests, enforce 90% line and branch coverage
mvn spring-boot:run       # start on http://localhost:8080
```

GitHub Actions (`.github/workflows/ci.yml`) runs the same `mvn clean verify` on every push and pull request to `main`
posts a test and coverage summary on the run page, and uploads the coverage report as a build artifact.

The coverage report is written to `target/site/jacoco/index.html`. The build fails if line or branch
coverage falls below 90%.

To run a jar instead: `mvn clean package && java -jar target/fafsa-edit-processor-0.1.0-SNAPSHOT.jar`.

## API

`POST /api/v1/validations` with a JSON application. Returns **200** with a report whenever validation
ran, including when the application is invalid. Returns **400** (RFC 7807 problem JSON) when the body is
not valid JSON or has wrong types (bad date, unknown `dependencyStatus` or `maritalStatus`).

### Example: valid application

```bash
curl -s -X POST localhost:8080/api/v1/validations -H 'Content-Type: application/json' -d '{
  "studentInfo": {"firstName":"Jane","lastName":"Smith","ssn":"123456789","dateOfBirth":"2003-05-15"},
  "dependencyStatus": "dependent",
  "maritalStatus": "single",
  "household": {"numberInHousehold": 4, "numberInCollege": 1},
  "income": {"studentIncome": 5000, "parentIncome": 65000},
  "stateOfResidence": "CA"
}'
```

Abbreviated response:

```json
{
  "status": "VALID",
  "summary": {"passed": 6, "failedErrors": 0, "failedWarnings": 0, "skipped": 1, "errored": 0},
  "results": [
    {"ruleId": "EDIT-001", "ruleName": "Student Age", "status": "PASSED", "severity": "ERROR", "violations": [], "note": null},
    "... EDIT-002 to EDIT-006 ...",
    {"ruleId": "EDIT-007", "ruleName": "Marital Status", "status": "SKIPPED", "severity": "ERROR",
     "violations": [], "note": "Student is single; spouse information is not required."}
  ]
}
```

### Example: invalid application

Send `src/test/resources/samples/invalid.json`. The overall `status` is `INVALID` and every one of the 7
rules reports `FAILED` with violations such as:

```json
{
  "ruleId": "EDIT-005", "ruleName": "Household Logic", "status": "FAILED", "severity": "ERROR",
  "violations": [{
    "field": "household.numberInCollege",
    "message": "Number in college (5) cannot exceed number in household (2).",
    "suggestion": "Lower the number in college or raise the household size."
  }]
}
```

### Batch validation

`POST /api/v1/validations/batch` validates up to `fafsa.batch.max-size` applications (default 1000) in
parallel. Reports come back in input order, with the `index` of each application. An empty batch, a batch
over the limit, or a `null` entry is a 400. Validation failures are never errors: they appear in the item's report.

```bash
curl -s -X POST localhost:8080/api/v1/validations/batch -H 'Content-Type: application/json' \
  -d "{\"applications\": [$(cat src/test/resources/samples/valid.json), $(cat src/test/resources/samples/invalid.json)]}"
```

```json
{
  "total": 2,
  "countsByStatus": {"VALID": 1, "VALID_WITH_WARNINGS": 0, "INVALID": 1, "INCOMPLETE": 0},
  "items": [
    {"index": 0, "report": {"status": "VALID", "...": "..."}},
    {"index": 1, "report": {"status": "INVALID", "...": "..."}}
  ]
}
```

### Overall status values

| Status | Meaning |
|---|---|
| `VALID` | No rule failed. |
| `VALID_WITH_WARNINGS` | Only WARNING-severity rules failed. |
| `INVALID` | At least one ERROR-severity rule failed. |
| `INCOMPLETE` | A rule crashed and nothing worse was found, so validity can't be confirmed. |

Rule statuses are `PASSED`, `FAILED`, `SKIPPED` (rule does not apply) and `ERRORED` (rule crashed).

## Operations

| Endpoint | Purpose |
|---|---|
| `GET /actuator/health` | Liveness and readiness |
| `GET /actuator/prometheus` | Prometheus scrape: `fafsa_validations_total{status}`, `fafsa_rule_failures_total{rule,severity}`, `fafsa_rule_errors_total{rule}`, `fafsa_validation_duration_seconds` |
| `GET /actuator/metrics` | Same metrics as JSON |

Only health, info, metrics and prometheus are exposed. Every response carries an `X-Request-Id` header
(a safe client-supplied value is reused, otherwise a UUID), and the id appears in each log line.
Application bodies and SSNs are never logged.

## Optional API-key authentication

Off by default, so the service runs without setup. To turn it on:

```bash
FAFSA_SECURITY_ENABLED=true FAFSA_API_KEY='choose-a-long-random-value' mvn spring-boot:run

curl -s -X POST localhost:8080/api/v1/validations -H 'Content-Type: application/json' \\
  -H 'X-API-Key: choose-a-long-random-value' -d @src/test/resources/samples/valid.json
```

With it on, every path needs the `X-API-Key` header and returns `401` otherwise. The only open
path is `GET /actuator/health`, for load balancer probes. The app refuses to start if auth is enabled
and no key is set. The key comes from the environment only and is never logged.

## Rules

| Id | Name | Fails when |
|---|---|---|
| EDIT-001 | Student Age | DOB missing, in the future, or student is under 14 on the request date |
| EDIT-002 | SSN Format | Student SSN missing or not 9 digits (`123456789` or `123-45-6789`); spouse SSN, if given, not 9 digits |
| EDIT-003 | Dependent Parent Income | Dependent and parent income missing (skipped if independent) |
| EDIT-004 | Income Validation | Student or parent income is negative |
| EDIT-005 | Household Logic | Household < 1, college < 0, or college > household |
| EDIT-006 | State Code | State missing or not a valid US state/DC/territory code |
| EDIT-007 | Marital Status | Married and spouse first name, last name or SSN missing (skipped if single) |

## Configuration

`src/main/resources/application.yml` lets you disable a rule or change its severity without code changes:

```yaml
fafsa:
  edits:
    rules:
      EDIT-006: { enabled: true, severity: WARNING }
```

Any Spring property mechanism works, for example `--fafsa.edits.rules.EDIT-004.enabled=false`.

## Adding a rule

Create a `@Component` that implements `EditRule` in `com.example.fafsa.edits.rules`. Spring registers it
and the engine runs it. No other file needs to change. See `StateCodeRule` for a small example.

## Project layout

```
model/    immutable request records
rules/    EditRule interface and the 7 rule implementations
engine/   EditEngine (runs rules, aggregates), config properties, result types
api/      REST controller and error handler
```

## Time spent

About 1.5 hours of active time (roughly 2h15m wall-clock between the first and last commit, including optional extras beyond the required scope). Built with AI assistance (Kiro).
