# Getting Started

### Reference Documentation
For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.0.5/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.0.5/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.0.5/reference/web/servlet.html)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.0.5/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Validation](https://docs.spring.io/spring-boot/4.0.5/reference/io/validation.html)
* [Spring Boot Actuator](https://docs.spring.io/spring-boot/4.0.5/reference/actuator/index.html)

### Guides
The following guides illustrate how to use some features concretely:

* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)
* [Accessing Data with JPA](https://spring.io/guides/gs/accessing-data-jpa/)
* [Validation](https://spring.io/guides/gs/validating-form-input/)
* [Building a RESTful Web Service with Spring Boot Actuator](https://spring.io/guides/gs/actuator-service/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.

# API Comparison: REST vs GraphQL with Spring Boot

This project is the practical artifact for the bachelor thesis **"A comparative study of REST vs GraphQL APIs using Java Spring Boot"**. It implements the same Student-Course domain through REST and GraphQL and provides scripts for reproducible benchmark execution.

## 1. Technology Stack

- Java: OpenJDK 25.0.1
- Maven: 3.9.12
- Spring Boot: 4.0.5
- Database: PostgreSQL 17.9
- Containerization: Docker Desktop / Docker Compose
- Benchmarking: Apache JMeter 5.6.3
- Latency simulation: Toxiproxy
- Synthetic data generation: Datafaker

## 2. Project Structure

```text
api_comparison:
- src             # Spring Boot source code
- benchmark:
    plans/        # JMeter .jmx test plans
    scripts/      # Benchmark and analysis scripts
    summary/      # Aggregated CSV result files
    figures/      # Exported thesis figures
    results/      # Raw JMeter result files generated during benchmark runs
    reports/      # JMeter HTML reports generated during benchmark runs
    logs/             # JMeter execution logs
    system-metrics/   # Docker stats CSV files
    archive/          # Archived pilot runs
- docker-compose.yml
- pom.xml
- HELP.md
```

## 3. Starting the Application

The project is designed to run through Docker Compose. The application, PostgreSQL database, and Toxiproxy are defined in `docker-compose.yml`.

### 3.1 Start with the development dataset

```bash
SEED_MODE=dev docker compose up --build
```

The development dataset contains:
```text
20 students
10 courses
50 enrollments
```

### 3.2 Start with the small benchmark dataset

```bash
SEED_MODE=benchmark-small docker compose up --build
```

The small benchmark dataset contains:
```text
500 students
50 courses
2,500 enrollments
```

### 3.3 Start with the medium benchmark dataset

```bash
SEED_MODE=benchmark-medium docker compose up --build
```

The medium benchmark dataset contains:
```text
5,000 students
200 courses
25,000 enrollments
```

> Note: If `APP_SEED_CLEAR_BEFORE_SEED` is set to `"true"` in `docker-compose.yml`, the database is cleared and regenerated when the application starts. Do not restart the application during a benchmark matrix.

## 4. Stopping the Application
Stop the containers without deleting the database volume:

```bash
docker compose down
```

Do **not** use this unless the database volume should be deleted:
```bash
docker compose down -v
```

## 5. Basic Health Checks

### 5.1 Check application health

```bash
curl -s "http://localhost:8080/actuator/health"
```

Expected output: "status":"UP"

### 5.2 Check dataset sizes

```bash
docker exec thesis-postgres psql -U thesisuser -d thesisdb -c "
select
  (select count(*) from students) as students,
  (select count(*) from courses) as courses,
  (select count(*) from enrollments) as enrollments;
"
```

## 6. Example API Requests

### 6.1 REST: student list

```bash
curl -s "http://localhost:8080/api/students?page=0&size=20"
```

### 6.2 REST: student detail

```bash
curl -s "http://localhost:8080/api/students/1"
```

### 6.3 REST: courses of a student

```bash
curl -s "http://localhost:8080/api/students/1/courses"
```

### 6.4 GraphQL: student list

```bash
curl -X POST "http://localhost:8080/graphql" \
  -H "Content-Type: application/json" \
  -d '{"query":"{ students(page: 0, size: 20) { id firstName lastName semester } }"}'
```

### 6.5 GraphQL: student with courses

```bash
curl -X POST "http://localhost:8080/graphql" \
  -H "Content-Type: application/json" \
  -d '{"query":"{ student(id: 1) { id firstName lastName courses { id code title ects } } }"}'
```

### 6.6 GraphQL: course with students

```bash
curl -X POST "http://localhost:8080/graphql" \
  -H "Content-Type: application/json" \
  -d '{"query":"{ course(id: 1) { id code title ects students { id firstName lastName semester } } }"}'
```

## 7. Toxiproxy Setup for Increased-Latency Benchmarks
Toxiproxy is used to simulate increased network latency for UC3 and UC4.

### 7.1 Check whether Toxiproxy is running

```bash
curl -s "http://localhost:8474/proxies"
```

### 7.2 Create the API proxy
Create the proxy:

```bash
curl -s -X POST "http://localhost:8474/proxies" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "api_proxy",
    "listen": "0.0.0.0:8666",
    "upstream": "app:8080"
  }'
```

### 7.3 Test the proxy

```bash
curl -s "http://localhost:8666/actuator/health"
```

### 7.4 Add 150 ms latency

```bash
curl -s -X POST "http://localhost:8474/proxies/api_proxy/toxics" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "latency_downstream",
    "type": "latency",
    "stream": "downstream",
    "toxicity": 1.0,
    "attributes": {
      "latency": 150,
      "jitter": 0
    }
  }'
```

### 7.5 Verify direct vs. proxy response time

Direct application access:

```bash
curl -w "direct_time=%{time_total}\n" -o /dev/null -s "http://localhost:8080/api/students/1"
```

Access through Toxiproxy:

```bash
curl -w "proxy_time=%{time_total}\n" -o /dev/null -s "http://localhost:8666/api/students/1"
```

The proxy request should be noticeably slower.

## 8. JMeter Benchmark Plans

The JMeter plans are stored in:

```text
benchmark/plans/
```

The final benchmark plans are:

```text
rest_uc1_student_list.jmx
graphql_uc1_student_list.jmx
rest_uc2_student_detail.jmx
graphql_uc2_student_detail.jmx
rest_uc3_student_with_courses.jmx
graphql_uc3_student_with_courses.jmx
rest_uc4_course_with_students.jmx
graphql_uc4_course_with_students.jmx
rest_uc5_minimal_fields_view.jmx
graphql_uc5_minimal_fields_view.jmx
```

For real benchmark execution, JMeter should be used in CLI mode, not GUI mode.

## 9. Benchmark Scripts

The benchmark scripts are stored in:

```text
benchmark/scripts/
```

### 9.1 Run one benchmark configuration

Command format:

```bash
./benchmark/scripts/run_one.sh <api> <scenario> <dataset> <users> <network> <run> [duration] [warmup]
```

Example baseline run:

```bash
./benchmark/scripts/run_one.sh rest uc3 small 10 baseline 1 60 15
```

Example increased-latency run:

```bash
./benchmark/scripts/run_one.sh graphql uc3 small 10 latency 1 60 15
```

Meaning:

```text
api:       rest | graphql
scenario:  uc1 | uc2 | uc3 | uc4 | uc5
dataset:   small | medium
users:     1 | 10 | 50 | 100
network:   baseline | latency
run:       1 | 2 | 3
duration:  measurement duration in seconds
warmup:    warm-up duration in seconds
```

### 9.2 Analyze one benchmark run

```bash
./benchmark/scripts/analyze_one.py rest uc3 small 10 baseline 1
```

This creates a per-run summary file in:

```text
benchmark/summary/
```

### 9.3 Run the full baseline matrix

The baseline matrix includes:

```text
APIs:       REST and GraphQL
Scenarios:  UC1, UC2, UC3, UC4, UC5
Datasets:   small or medium
Users:      1, 10, 50, 100
Runs:       3
```

Run for the small dataset:

```bash
time ./benchmark/scripts/run_baseline_matrix.sh small 60 15 3 | tee benchmark/logs/baseline_small_matrix.log
```

Run for the medium dataset:

```bash
time ./benchmark/scripts/run_baseline_matrix.sh medium 60 15 3 | tee benchmark/logs/baseline_medium_matrix.log
```

### 9.4 Run the increased-latency matrix

The latency matrix includes only UC3 and UC4:

```text
APIs:       REST and GraphQL
Scenarios:  UC3, UC4
Datasets:   small or medium
Users:      1, 10, 50, 100
Runs:       3
```

Run for the small dataset:

```bash
time ./benchmark/scripts/run_latency_matrix.sh small 60 15 3 | tee benchmark/logs/latency_small_matrix.log
```

Run for the medium dataset:

```bash
time ./benchmark/scripts/run_latency_matrix.sh medium 60 15 3 | tee benchmark/logs/latency_medium_matrix.log
```

## 10. Merging and Aggregating Results

### 10.1 Merge baseline results

Small dataset:

```bash
./benchmark/scripts/merge_summaries.py \
  --dataset small \
  --network baseline \
  --output benchmark/summary/combined_baseline_small.csv
```

Medium dataset:

```bash
./benchmark/scripts/merge_summaries.py \
  --dataset medium \
  --network baseline \
  --output benchmark/summary/combined_baseline_medium.csv
```

### 10.2 Aggregate baseline results

Small dataset:

```bash
./benchmark/scripts/aggregate_summary.py \
  --input benchmark/summary/combined_baseline_small.csv \
  --output benchmark/summary/aggregated_baseline_small.csv
```

Medium dataset:

```bash
./benchmark/scripts/aggregate_summary.py \
  --input benchmark/summary/combined_baseline_medium.csv \
  --output benchmark/summary/aggregated_baseline_medium.csv
```

### 10.3 Merge latency results

Small dataset:

```bash
./benchmark/scripts/merge_summaries.py \
  --dataset small \
  --network latency \
  --output benchmark/summary/combined_latency_small.csv
```

Medium dataset:

```bash
./benchmark/scripts/merge_summaries.py \
  --dataset medium \
  --network latency \
  --output benchmark/summary/combined_latency_medium.csv
```

### 10.4 Aggregate latency results

Small dataset:

```bash
./benchmark/scripts/aggregate_summary.py \
  --input benchmark/summary/combined_latency_small.csv \
  --output benchmark/summary/aggregated_latency_small.csv
```

Medium dataset:

```bash
./benchmark/scripts/aggregate_summary.py \
  --input benchmark/summary/combined_latency_medium.csv \
  --output benchmark/summary/aggregated_latency_medium.csv
```

### 10.5 Create the combined final aggregated file

```bash
head -n 1 benchmark/summary/aggregated_baseline_small.csv > benchmark/summary/aggregated_all.csv

tail -n +2 benchmark/summary/aggregated_baseline_small.csv >> benchmark/summary/aggregated_all.csv
tail -n +2 benchmark/summary/aggregated_baseline_medium.csv >> benchmark/summary/aggregated_all.csv
tail -n +2 benchmark/summary/aggregated_latency_small.csv >> benchmark/summary/aggregated_all.csv
tail -n +2 benchmark/summary/aggregated_latency_medium.csv >> benchmark/summary/aggregated_all.csv
```

## 11. Expected Result Counts

Baseline per dataset:

```text
2 APIs × 5 scenarios × 4 user levels × 3 runs = 120 runs
```

Latency per dataset:

```text
2 APIs × 2 scenarios × 4 user levels × 3 runs = 48 runs
```

Aggregated final file:

```text
aggregated_all.csv = 112 data rows + 1 header row = 113 lines
```

## 12. Output Files

Important output folders:

```text
- benchmark/results/          # Raw JMeter .jtl files and database stats JSON files
- benchmark/reports/          # JMeter HTML reports
- benchmark/logs/             # JMeter logs
- benchmark/system-metrics/   # Docker stats CSV files
- benchmark/summary/          # Summary and aggregated CSV files
- benchmark/figures/          # Exported figures used in the thesis
```

The most important final analysis files are:

```text
benchmark/summary/aggregated_all.csv
benchmark_results.xlsx
benchmark/figures/
```

## 13. Notes on Reproducibility

- Use Docker Compose to start the application and database.
- Use the same dataset mode during a benchmark matrix.
- Do not restart the application during a benchmark matrix.
- Use JMeter CLI mode for final benchmark execution.
- Store warm-up results separately and exclude them from final analysis.
- Archive pilot runs separately so that they are not included in the final results.
- The benchmark scripts produce deterministic file names based on API, scenario, dataset, users, network condition, and run number.
