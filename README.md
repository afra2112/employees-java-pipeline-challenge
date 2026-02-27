# Employee Data Pipeline

Spring Boot 3.3 + Java 21 pipeline that fetches employees from a REST API, validates the data, computes analytics, and generates reports.

## How it works

```
1. Fetch    → WebClient calls the API; retries on 5xx/429 with exponential backoff
2. Validate → every record is checked for schema errors AND business rules;
              all errors per record are collected (not just the first)
3. Analyse  → streams + Collectors.groupingBy compute counts and averages;
              anomalies and data-quality recommendations are generated
4. Report   → formatted table printed to console; CSV and JSON written to ./reports/
```

## Project structure

```
employee-pipeline/
├── pom.xml
└── src/
    ├── main/java/com/challenge/pipeline/
    │   ├── PipelineApplication.java          ← Spring Boot entry point
    │   ├── config/
    │   │   └── WebClientConfig.java          ← WebClient Spring bean
    │   ├── model/
    │   │   ├── Employee.java                 ← @Data @Builder
    │   │   ├── ApiResponse.java              ← API envelope wrapper
    │   │   └── ValidationResult.java         ← Java record (immutable)
    │   ├── service/
    │   │   ├── ApiService.java               ← WebClient + AtomicInteger retry + telemetry
    │   │   ├── ValidationService.java        ← collects all errors per record
    │   │   ├── AnalyticsService.java         ← streams, groupingBy, recommendations
    │   │   └── ReportService.java            ← console table, CSV, JSON
    │   └── runner/
    │       └── PipelineRunner.java           ← orchestrates the 4 steps
    └── test/java/com/challenge/pipeline/
        ├── ValidationServiceTest.java
        └── AnalyticsServiceTest.java
```

## Requirements

- Java 21
- Maven 3.9+
- Internet access (to reach `dummy.restapiexample.com`)

## How to run

```bash
# Build
mvn clean package -DskipTests

# Run
java -jar target/employee-pipeline-1.0.0.jar``
```

## Configuration

| Property | Default | Description |
|---|---|---|
| `api.base-url` | `https://dummy.restapiexample.com` | API host |
| `api.endpoint` | `/api/v1/employees` | Endpoint path |
| `api.max-retries` | `3` | Max retry attempts on failure |
| `report.output.folder` | `./reports` | Output directory |

## Retry behaviour

| HTTP Status | Action |
|---|---|
| 2xx | Parse and continue |
| 4xx (not 429) | Stop immediately — client error, no point retrying |
| 429 | Retry with backoff — rate limited |
| 5xx | Retry with backoff — server error |
| Network error | Retry with backoff |

Backoff: attempt 1 → 2s · attempt 2 → 4s · attempt 3 → 8s

## Sample console output

```
══════════════════════════════════════════════════════════════
  EMPLOYEE PIPELINE REPORT
  Generated: 2024-11-01 14:23:05
══════════════════════════════════════════════════════════════
  Fetched from API : 24
  Valid records    : 22
  Invalid records  : 2
──────────────────────────────────────────────────────────────

  EMPLOYEES BY DEPARTMENT
  ──────────────────────────────────────────────────────────────
  Department              Count      Avg. Salary
  ──────────────────────────────────────────────────────────────
  Engineering                 5      $     245800
  Marketing                   4      $     118200
  Finance                     3      $     189500

  EMPLOYEES BY AGE GROUP
  ──────────────────────────────────────────────────────────────
  Age Group               Count
  ──────────────────────────────────────────────────────────────
  30-39                       9
  Under 30                    6
  40-49                       5
  50+                         2

  BREAKDOWN: DEPARTMENT × AGE GROUP
  ──────────────────────────────────────────────────────────────
  Segment                                    Count
  ──────────────────────────────────────────────────────────────
  Engineering — 30-39                            3
  Marketing — Under 30                           2

  ANOMALIES
  ──────────────────────────────────────────────────────────────
  [!] Employee 'Tiger Nixon' (id=3) is 61 years old with salary $320800 — unusual for the age

  RECOMMENDATIONS
  ──────────────────────────────────────────────────────────────
  →  Data quality looks good — no significant patterns detected

══════════════════════════════════════════════════════════════
```

## Output files (./reports/)

| File | Content |
|---|---|
| `employee_analytics.csv` | Department × Age Group counts |
| `employee_report.json` | Full report: summary, stats, anomalies, recommendations, invalid records |
