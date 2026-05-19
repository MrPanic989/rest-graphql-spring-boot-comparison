#!/usr/bin/env bash
set -euo pipefail

# Example:
# ./benchmark/scripts/run_one.sh rest uc1 small 1 baseline 1 60 15

API="${1:-}"
SCENARIO="${2:-}"
DATASET="${3:-}"
USERS="${4:-}"
NETWORK="${5:-}"
RUN="${6:-}"
DURATION="${7:-60}"
WARMUP="${8:-15}"

RAMPUP="${RAMPUP:-1}"

APP_CONTAINER="${APP_CONTAINER:-thesis-app}"
DB_CONTAINER="${DB_CONTAINER:-thesis-postgres}"

if [[ -z "$API" || -z "$SCENARIO" || -z "$DATASET" || -z "$USERS" || -z "$NETWORK" || -z "$RUN" ]]; then
  echo "Usage: $0 <api> <scenario> <dataset> <users> <network> <run> [duration] [warmup]"
  echo "Example: $0 rest uc1 small 1 baseline 1 60 15"
  exit 1
fi

API="$(echo "$API" | tr '[:upper:]' '[:lower:]')"
SCENARIO="$(echo "$SCENARIO" | tr '[:upper:]' '[:lower:]')"
DATASET="$(echo "$DATASET" | tr '[:upper:]' '[:lower:]')"
NETWORK="$(echo "$NETWORK" | tr '[:upper:]' '[:lower:]')"

JMETER_HOST="${JMETER_HOST:-localhost}"

case "$NETWORK" in
  latency|increased-latency)
    JMETER_PORT="${JMETER_PORT:-8666}"
    ;;
  baseline)
    JMETER_PORT="${JMETER_PORT:-8080}"
    ;;
  *)
    echo "Unknown network condition: $NETWORK"
    echo "Expected: baseline, latency, or increased-latency"
    exit 1
    ;;
esac

case "${API}_${SCENARIO}" in
  rest_uc1)
    PLAN="benchmark/plans/rest_uc1_student_list.jmx"
    ;;
  graphql_uc1)
    PLAN="benchmark/plans/graphql_uc1_student_list.jmx"
    ;;
  rest_uc2)
    PLAN="benchmark/plans/rest_uc2_student_detail.jmx"
    ;;
  graphql_uc2)
    PLAN="benchmark/plans/graphql_uc2_student_detail.jmx"
    ;;
  rest_uc3)
    PLAN="benchmark/plans/rest_uc3_student_with_courses.jmx"
    ;;
  graphql_uc3)
    PLAN="benchmark/plans/graphql_uc3_student_with_courses.jmx"
    ;;
  rest_uc4)
    PLAN="benchmark/plans/rest_uc4_course_with_students.jmx"
    ;;
  graphql_uc4)
    PLAN="benchmark/plans/graphql_uc4_course_with_students.jmx"
    ;;
  rest_uc5)
    PLAN="benchmark/plans/rest_uc5_minimal_fields_view.jmx"
    ;;
  graphql_uc5)
    PLAN="benchmark/plans/graphql_uc5_minimal_fields_view.jmx"
    ;;
  *)
    echo "Unknown api/scenario combination: ${API}_${SCENARIO}"
    exit 1
    ;;
esac

if [[ ! -f "$PLAN" ]]; then
  echo "JMeter plan not found: $PLAN"
  exit 1
fi

ID="${API}_${SCENARIO}_${DATASET}_${USERS}vu_${NETWORK}_run${RUN}"

RESULT_DIR="benchmark/results"
REPORT_DIR="benchmark/reports/${ID}"
METRICS_DIR="benchmark/system-metrics"
LOG_DIR="benchmark/logs"

JTL_FILE="${RESULT_DIR}/${ID}.jtl"
STATS_FILE="${RESULT_DIR}/${ID}_stats.json"
DOCKER_METRICS_FILE="${METRICS_DIR}/${ID}_docker.csv"
JMETER_LOG_FILE="${LOG_DIR}/${ID}_jmeter.log"
WARMUP_JTL_FILE="${RESULT_DIR}/${ID}_warmup.jtl"
WARMUP_LOG_FILE="${LOG_DIR}/${ID}_warmup.log"

mkdir -p "$RESULT_DIR" "$METRICS_DIR" "$LOG_DIR" "benchmark/reports"

echo "============================================="
echo "Benchmark run"
echo "=============================================="
echo "ID:         $ID"
echo "Plan:       $PLAN"
echo "API:        $API"
echo "Scenario:   $SCENARIO"
echo "Dataset:    $DATASET"
echo "Users:      $USERS"
echo "Network:    $NETWORK"
echo "Run:        $RUN"
echo "Warm-up:    ${WARMUP}s"
echo "JMeter host:$JMETER_HOST"
echo "JMeter port:$JMETER_PORT"
echo "Duration:   ${DURATION}s"
echo "Ramp-up:    ${RAMPUP}s"
echo "App:        $APP_CONTAINER"
echo "DB:         $DB_CONTAINER"
echo "==============================================="

echo "Checking application availability..."
curl -fsS "http://localhost:8080/actuator/health" > /dev/null || {
  echo "Application is not reachable at http://localhost:8080"
  exit 1
}

echo "Running warm-up..."
rm -f "$WARMUP_JTL_FILE" "$WARMUP_LOG_FILE"
jmeter -n \
  -t "$PLAN" \
  -Jhost="$JMETER_HOST" \
  -Jport="$JMETER_PORT" \
  -Jusers="$USERS" \
  -Jrampup="$RAMPUP" \
  -Jduration="$WARMUP" \
  -l "$WARMUP_JTL_FILE" \
  > "$WARMUP_LOG_FILE" 2>&1

#rm -f "$WARMUP_JTL_FILE"
#Warm-up results are kept for reproducibilitt but excluded from analysis

echo "Resetting database statistics after warm-up..."
curl -fsS -X POST "http://localhost:8080/admin/stats/reset" > /dev/null

echo "Preparing result files..."
rm -f "$JTL_FILE" "$STATS_FILE" "$DOCKER_METRICS_FILE" "$JMETER_LOG_FILE"
rm -rf "$REPORT_DIR"

collect_docker_stats() {
  echo "timestamp,container,cpu_percent,memory_usage" > "$DOCKER_METRICS_FILE"

  while true; do
    ts="$(date +%s)"
    docker stats "$APP_CONTAINER" "$DB_CONTAINER" --no-stream \
      --format "${ts},{{.Name}},{{.CPUPerc}},{{.MemUsage}}" \
      >> "$DOCKER_METRICS_FILE" 2>/dev/null || true
    sleep 1
  done
}

echo "Starting docker stats collection..."
collect_docker_stats &
STATS_PID=$!

cleanup() {
  if [[ -n "${STATS_PID:-}" ]]; then
    kill "$STATS_PID" 2>/dev/null || true
    wait "$STATS_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT

echo "Running JMeter measurement..."
jmeter -n \
  -t "$PLAN" \
  -Jhost="$JMETER_HOST" \
  -Jport="$JMETER_PORT" \
  -Jusers="$USERS" \
  -Jrampup="$RAMPUP" \
  -Jduration="$DURATION" \
  -l "$JTL_FILE" \
  -e \
  -o "$REPORT_DIR" \
  > "$JMETER_LOG_FILE" 2>&1

echo "Stopping docker stats collection..."
cleanup
trap - EXIT

echo "Saving database statistics..."
curl -fsS "http://localhost:8080/admin/stats" > "$STATS_FILE"

RAW_JTL_ROWS=$(( $(wc -l < "$JTL_FILE") - 1 ))

echo "=============================================="
echo "Run completed"
echo "==============================================="
echo "JTL:            $JTL_FILE"
echo "Warm-up JTL:    $WARMUP_JTL_FILE"
echo "Stats:          $STATS_FILE"
echo "Docker metrics: $DOCKER_METRICS_FILE"
echo "JMeter log:     $JMETER_LOG_FILE"
echo "Warm-up log:    $WARMUP_LOG_FILE"
echo "HTML report:    $REPORT_DIR/index.html"
echo "Raw JTL rows:   $RAW_JTL_ROWS"
echo "============================================="