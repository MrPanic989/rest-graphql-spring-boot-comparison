#!/usr/bin/env python3

import argparse
import csv
import statistics
from pathlib import Path
from collections import defaultdict


GROUP_COLUMNS = [
    "api",
    "scenario",
    "dataset",
    "users",
    "network",
]

NUMERIC_COLUMNS = [
    "samples",
    "errors",
    "error_rate_percent",
    "duration_s",
    "throughput",
    "median_latency_ms",
    "p95_latency_ms",
    "avg_latency_ms",
    "avg_response_bytes",
    "avg_sent_bytes",
    "sql_per_sample",
    "entity_loads_per_sample",
    "collection_loads_per_sample",
    "app_avg_cpu_percent",
    "app_avg_memory_mib",
    "db_avg_cpu_percent",
    "db_avg_memory_mib",
]


def parse_args():
    parser = argparse.ArgumentParser(
        description="Aggregate benchmark summary CSV rows over repeated runs."
    )

    parser.add_argument(
        "--input",
        required=True,
        help="Combined summary CSV file, e.g. benchmark/summary/combined_baseline_small.csv"
    )

    parser.add_argument(
        "--output",
        required=True,
        help="Output aggregated CSV file."
    )

    return parser.parse_args()


def to_float(value):
    try:
        return float(value)
    except (TypeError, ValueError):
        return 0.0


def scenario_number(value):
    if value.lower().startswith("uc"):
        try:
            return int(value[2:])
        except ValueError:
            return 0
    return 0


def main():
    args = parse_args()

    input_file = Path(args.input)
    output_file = Path(args.output)

    if not input_file.exists():
        raise SystemExit(f"Input file not found: {input_file}")

    groups = defaultdict(list)

    with open(input_file, newline="") as f:
        reader = csv.DictReader(f)

        for row in reader:
            key = tuple(row[col] for col in GROUP_COLUMNS)
            groups[key].append(row)

    output_rows = []

    for key, rows in groups.items():
        base = dict(zip(GROUP_COLUMNS, key))
        base["runs"] = len(rows)

        # Preserve run IDs for traceability
        base["run_ids"] = ";".join(row["run_id"] for row in rows)

        for col in NUMERIC_COLUMNS:
            values = [to_float(row[col]) for row in rows]

            mean_value = statistics.mean(values) if values else 0.0
            std_value = statistics.stdev(values) if len(values) > 1 else 0.0
            min_value = min(values) if values else 0.0
            max_value = max(values) if values else 0.0

            base[f"{col}_mean"] = f"{mean_value:.4f}"
            base[f"{col}_std"] = f"{std_value:.4f}"
            base[f"{col}_min"] = f"{min_value:.4f}"
            base[f"{col}_max"] = f"{max_value:.4f}"

        output_rows.append(base)

    output_rows.sort(
        key=lambda r: (
            r["dataset"],
            r["network"],
            r["api"],
            scenario_number(r["scenario"]),
            int(r["users"]),
        )
    )

    fieldnames = (
        GROUP_COLUMNS
        + ["runs", "run_ids"]
        + [f"{col}_{suffix}" for col in NUMERIC_COLUMNS for suffix in ["mean", "std", "min", "max"]]
    )

    output_file.parent.mkdir(parents=True, exist_ok=True)

    with open(output_file, "w", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        writer.writerows(output_rows)

    print(f"Aggregated {len(output_rows)} groups from {sum(len(v) for v in groups.values())} runs.")
    print(f"Output written to: {output_file}")


if __name__ == "__main__":
    main()