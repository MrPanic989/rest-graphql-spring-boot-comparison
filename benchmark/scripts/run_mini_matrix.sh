#!/usr/bin/env bash
set -euo pipefail

DATASET="${1:-small}"
NETWORK="${2:-baseline}"
RUN="${3:-99}"
DURATION="${4:-10}"
WARMUP="${5:-5}"

APIS=("rest" "graphql")
SCENARIOS=("uc1" "uc3")
USERS=("1" "10")

echo "==========================================="
echo "Mini benchmark matrix"
echo "============================================"
echo "Dataset:  $DATASET"
echo "Network:  $NETWORK"
echo "Run:      $RUN"
echo "Duration: ${DURATION}s"
echo "Warm-up:  ${WARMUP}s"
echo "============================================="

for api in "${APIS[@]}"; do
  for scenario in "${SCENARIOS[@]}"; do
    for users in "${USERS[@]}"; do
      echo
      echo "Running: $api $scenario $DATASET ${users}vu $NETWORK run$RUN"

      ./benchmark/scripts/run_one.sh \
        "$api" \
        "$scenario" \
        "$DATASET" \
        "$users" \
        "$NETWORK" \
        "$RUN" \
        "$DURATION" \
        "$WARMUP"

      ./benchmark/scripts/analyze_one.py \
        "$api" \
        "$scenario" \
        "$DATASET" \
        "$users" \
        "$NETWORK" \
        "$RUN"
    done
  done
done

echo
echo "Mini benchmark matrix completed."