#!/usr/bin/env python3

import csv
import json
import math
import sys
import statistics
from pathlib import Path


LABELS = {
    ("rest", "uc1"): "REST_UC1_Student_List",
    ("graphql", "uc1"): "GRAPHQL_UC1_Student_List",

    ("rest", "uc2"): "REST_UC2_Student_Detail",
    ("graphql", "uc2"): "GRAPHQL_UC2_Student_Detail",

    ("rest", "uc3"): "REST_UC3_Student_With_Courses_TOTAL",
    ("graphql", "uc3"): "GRAPHQL_UC3_Student_With_Courses",

    ("rest", "uc4"): "REST_UC4_Course_With_Students_TOTAL",
    ("graphql", "uc4"): "GRAPHQL_UC4_Course_With_Students",

    ("rest", "uc5"): "REST_UC5_Minimal_Fields_View_TOTAL",
    ("graphql", "uc5"): "GRAPHQL_UC5_Minimal_Fields_View",
}

#Percentile calculation using linerar interpolation over the sorted values (common convention)
def percentile(values, p):
    if not values:
        return 0.0

    values = sorted(values)

    if len(values) == 1:
        return values[0]

    rank = (len(values) - 1) * (p / 100.0)
    lower = math.floor(rank)
    upper = math.ceil(rank)

    if lower == upper:
        return values[int(rank)]

    lower_value = values[lower]
    upper_value = values[upper]
    weight = rank - lower

    return lower_value * (1 - weight) + upper_value * weight

#Median is computed using standard statistics.median function
def median(values):
    if not values:
        return 0.0

    return statistics.median(values)

def parse_cpu_percent(value):
    return float(value.replace("%", "").strip())


def parse_memory_to_mib(value):
    # Example: "635.1MiB / 7.653GiB"
    first_part = value.split("/")[0].strip()

    if first_part.endswith("KiB"):
        return float(first_part.replace("KiB", "").strip()) / 1024
    if first_part.endswith("MiB"):
        return float(first_part.replace("MiB", "").strip())
    if first_part.endswith("GiB"):
        return float(first_part.replace("GiB", "").strip()) * 1024
    if first_part.endswith("B"):
        return float(first_part.replace("B", "").strip()) / (1024 * 1024)

    return 0.0


def average(values):
    return sum(values) / len(values) if values else 0.0


def read_jtl(jtl_file, label):
    elapsed_values = []
    bytes_values = []
    sent_bytes_values = []
    timestamps = []
    errors = 0
    samples = 0
    labels_seen = set()

    with open(jtl_file, newline="") as f:
        reader = csv.DictReader(f)

        for row in reader:
            labels_seen.add(row["label"])

            if row["label"] != label:
                continue

            samples += 1
            elapsed_values.append(float(row["elapsed"]))
            bytes_values.append(float(row["bytes"]))
            sent_bytes_values.append(float(row["sentBytes"]))
            timestamps.append(int(row["timeStamp"]))

            if row["success"].lower() != "true":
                errors += 1

    duration_s = (max(timestamps) - min(timestamps)) / 1000 if len(timestamps) > 1 else 0.0
    throughput = samples / duration_s if duration_s > 0 else 0.0

    return {
        "samples": samples,
        "errors": errors,
        "error_rate_percent": (errors / samples * 100) if samples else 0.0,
        "duration_s": duration_s,
        "throughput": throughput,
        "median_latency_ms": median(elapsed_values),
        "p95_latency_ms": percentile(elapsed_values, 95),
        "avg_latency_ms": average(elapsed_values),
        "avg_response_bytes": average(bytes_values),
        "avg_sent_bytes": average(sent_bytes_values),
        "labels_seen": sorted(labels_seen),
    }


def read_stats(stats_file, samples):
    with open(stats_file) as f:
        stats = json.load(f)

    sql_total = stats.get("prepareStatementCount", 0)
    query_total = stats.get("queryExecutionCount", 0)
    entity_total = stats.get("entityLoadCount", 0)
    collection_total = stats.get("collectionLoadCount", 0)

    return {
        "sql_total": sql_total,
        "query_execution_total": query_total,
        "entity_load_total": entity_total,
        "collection_load_total": collection_total,
        "sql_per_sample": (sql_total / samples) if samples else 0.0,
        "entity_loads_per_sample": (entity_total / samples) if samples else 0.0,
        "collection_loads_per_sample": (collection_total / samples) if samples else 0.0,
    }


def read_docker_metrics(docker_file):
    result = {}

    if not docker_file.exists():
        return result

    by_container = {}

    with open(docker_file, newline="") as f:
        reader = csv.DictReader(f)

        for row in reader:
            container = row["container"]
            cpu = parse_cpu_percent(row["cpu_percent"])
            mem = parse_memory_to_mib(row["memory_usage"])

            by_container.setdefault(container, {"cpu": [], "memory_mib": []})
            by_container[container]["cpu"].append(cpu)
            by_container[container]["memory_mib"].append(mem)

    for container, values in by_container.items():
        result[container] = {
            "avg_cpu_percent": average(values["cpu"]),
            "max_cpu_percent": max(values["cpu"]) if values["cpu"] else 0.0,
            "avg_memory_mib": average(values["memory_mib"]),
            "max_memory_mib": max(values["memory_mib"]) if values["memory_mib"] else 0.0,
            "samples": len(values["cpu"]),
        }

    return result


def main():
    if len(sys.argv) != 7:
        print("Usage: analyze_one.py <api> <scenario> <dataset> <users> <network> <run>")
        print("Example: analyze_one.py rest uc1 small 1 baseline 99")
        sys.exit(1)

    api = sys.argv[1].lower()
    scenario = sys.argv[2].lower()
    dataset = sys.argv[3].lower()
    users = sys.argv[4]
    network = sys.argv[5].lower()
    run = sys.argv[6]

    label = LABELS.get((api, scenario))
    if not label:
        print(f"No label mapping found for {api} {scenario}")
        sys.exit(1)

    run_id = f"{api}_{scenario}_{dataset}_{users}vu_{network}_run{run}"

    jtl_file = Path(f"benchmark/results/{run_id}.jtl")
    stats_file = Path(f"benchmark/results/{run_id}_stats.json")
    docker_file = Path(f"benchmark/system-metrics/{run_id}_docker.csv")

    if not jtl_file.exists():
        print(f"JTL file not found: {jtl_file}")
        sys.exit(1)

    if not stats_file.exists():
        print(f"Stats file not found: {stats_file}")
        sys.exit(1)

    jtl = read_jtl(jtl_file, label)
    stats = read_stats(stats_file, jtl["samples"])
    docker = read_docker_metrics(docker_file)

    print()
    print(run_id)
    print("=" * 70)
    print(f"Label used:                 {label}")
    print(f"Samples:                    {jtl['samples']}")
    print(f"Errors:                     {jtl['errors']}")
    print(f"Error rate:                 {jtl['error_rate_percent']:.2f}%")
    print(f"Duration:                   {jtl['duration_s']:.2f} s")
    print(f"Throughput:                 {jtl['throughput']:.2f} samples/s")
    print(f"Median latency:             {jtl['median_latency_ms']:.2f} ms")
    print(f"95th percentile latency:    {jtl['p95_latency_ms']:.2f} ms")
    print(f"Average latency:            {jtl['avg_latency_ms']:.2f} ms")
    print(f"Average response bytes:     {jtl['avg_response_bytes']:.2f}")
    print(f"Average sent bytes:         {jtl['avg_sent_bytes']:.2f}")
    print(f"SQL statements total:       {stats['sql_total']}")
    print(f"SQL statements/sample:      {stats['sql_per_sample']:.2f}")
    print(f"Entity loads/sample:        {stats['entity_loads_per_sample']:.2f}")
    print(f"Collection loads/sample:    {stats['collection_loads_per_sample']:.2f}")

    print()
    print("Docker metrics")
    print("-" * 70)

    if not docker:
        print("No docker metrics found.")
    else:
        for container, values in docker.items():
            print(f"{container}:")
            print(f"docker samples:     {values['samples']}")
            print(f"avg CPU:            {values['avg_cpu_percent']:.2f}%")
            print(f"max CPU:            {values['max_cpu_percent']:.2f}%")
            print(f"avg memory:         {values['avg_memory_mib']:.2f} MiB")
            print(f"max memory:         {values['max_memory_mib']:.2f} MiB")

    summary_dir = Path("benchmark/summary")
    summary_dir.mkdir(parents=True, exist_ok=True)

    summary_file = summary_dir / f"{run_id}_summary.csv"

    with open(summary_file, "w", newline="") as f:
        fieldnames = [
            "run_id",
            "api",
            "scenario",
            "dataset",
            "users",
            "network",
            "run",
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
            "sql_total",
            "sql_per_sample",
            "entity_loads_per_sample",
            "collection_loads_per_sample",
            "app_avg_cpu_percent",
            "app_avg_memory_mib",
            "db_avg_cpu_percent",
            "db_avg_memory_mib",
        ]

        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()

        app = docker.get("thesis-app", {})
        db = docker.get("thesis-postgres", {})

        writer.writerow({
            "run_id": run_id,
            "api": api,
            "scenario": scenario,
            "dataset": dataset,
            "users": users,
            "network": network,
            "run": run,
            "samples": jtl["samples"],
            "errors": jtl["errors"],
            "error_rate_percent": f"{jtl['error_rate_percent']:.4f}",
            "duration_s": f"{jtl['duration_s']:.4f}",
            "throughput": f"{jtl['throughput']:.4f}",
            "median_latency_ms": f"{jtl['median_latency_ms']:.4f}",
            "p95_latency_ms": f"{jtl['p95_latency_ms']:.4f}",
            "avg_latency_ms": f"{jtl['avg_latency_ms']:.4f}",
            "avg_response_bytes": f"{jtl['avg_response_bytes']:.4f}",
            "avg_sent_bytes": f"{jtl['avg_sent_bytes']:.4f}",
            "sql_total": stats["sql_total"],
            "sql_per_sample": f"{stats['sql_per_sample']:.4f}",
            "entity_loads_per_sample": f"{stats['entity_loads_per_sample']:.4f}",
            "collection_loads_per_sample": f"{stats['collection_loads_per_sample']:.4f}",
            "app_avg_cpu_percent": f"{app.get('avg_cpu_percent', 0.0):.4f}",
            "app_avg_memory_mib": f"{app.get('avg_memory_mib', 0.0):.4f}",
            "db_avg_cpu_percent": f"{db.get('avg_cpu_percent', 0.0):.4f}",
            "db_avg_memory_mib": f"{db.get('avg_memory_mib', 0.0):.4f}",
        })

    print()
    print(f"Summary written to: {summary_file}")


if __name__ == "__main__":
    main()