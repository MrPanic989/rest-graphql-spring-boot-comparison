#!/usr/bin/env bash
set -euo pipefail

# Example:
# ./benchmark/scripts/run_latency_matrix.sh small 60 15 3

DATASET="${1:-small}"
DURATION="${2:-60}"
WARMUP="${3:-15}"
RUNS="${4:-3}"

NETWORK="latency"

APIS=("rest" "graphql")
SCENARIOS=("uc3" "uc4")
USERS=("1" "10" "50" "100")

echo "============================================="
echo "Latency benchmark matrix"
echo "=============================================="
echo "Dataset:  $DATASET"
echo "Network:  $NETWORK"
echo "Duration: ${DURATION}s"
echo "Warm-up:  ${WARMUP}s"
echo "Runs:     $RUNS"
echo "APIs:     ${APIS[*]}"
echo "Scenarios:${SCENARIOS[*]}"
echo "Users:    ${USERS[*]}"
echo "==============================================="

echo
echo "Checking application availability through Toxiproxy..."
curl -fsS "http://localhost:8666/actuator/health" > /dev/null || {
  echo "Application is not reachable through Toxiproxy at http://localhost:8666"
  exit 1
}

echo "Application is reachable through Toxiproxy."
echo

for run in $(seq 1 "$RUNS"); do
  echo "==============================================="
  echo "Starting latency run group: run${run}"
  echo "================================================"

  for api in "${APIS[@]}"; do
    for scenario in "${SCENARIOS[@]}"; do
      for users in "${USERS[@]}"; do
        echo
        echo "------------------------------------------------------------"
        echo "Running: API=$api Scenario=$scenario Dataset=$DATASET Users=${users} Network=$NETWORK Run=$run"
        echo "------------------------------------------------------------"

        ./benchmark/scripts/run_one.sh \
          "$api" \
          "$scenario" \
          "$DATASET" \
          "$users" \
          "$NETWORK" \
          "$run" \
          "$DURATION" \
          "$WARMUP"

        ./benchmark/scripts/analyze_one.py \
          "$api" \
          "$scenario" \
          "$DATASET" \
          "$users" \
          "$NETWORK" \
          "$run"
      done
    done
  done
done

echo
echo "==============================================="
echo "Latency benchmark matrix completed."
echo "================================================"