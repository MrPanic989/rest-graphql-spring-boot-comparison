#!/usr/bin/env python3

import argparse
import csv
from pathlib import Path


def parse_args():
    parser = argparse.ArgumentParser(
        description="Merge individual benchmark summary CSV files into one combined CSV."
    )

    parser.add_argument(
        "--summary-dir",
        default="benchmark/summary",
        help="Directory containing *_summary.csv files."
    )

    parser.add_argument(
        "--output",
        default="benchmark/summary/combined_summary.csv",
        help="Output CSV file."
    )

    parser.add_argument(
        "--run",
        default=None,
        help="Optional run filter, e.g. 99 or 1."
    )

    parser.add_argument(
        "--dataset",
        default=None,
        help="Optional dataset filter, e.g. small or medium."
    )

    parser.add_argument(
        "--network",
        default=None,
        help="Optional network filter, e.g. baseline or latency."
    )

    return parser.parse_args()


def to_int(value, default=0):
    try:
        return int(value)
    except (TypeError, ValueError):
        return default


def scenario_number(value):
    # uc1 -> 1, uc2 -> 2, ...
    if value and value.lower().startswith("uc"):
        return to_int(value[2:])
    return 0


def main():
    args = parse_args()

    summary_dir = Path(args.summary_dir)
    output_file = Path(args.output)

    if not summary_dir.exists():
        raise SystemExit(f"Summary directory not found: {summary_dir}")

    files = sorted(summary_dir.glob("*_summary.csv"))

    rows = []
    fieldnames = None

    for file in files:
        # Avoid accidentally reading the combined output itself
        if file.resolve() == output_file.resolve():
            continue

        with open(file, newline="") as f:
            reader = csv.DictReader(f)

            if fieldnames is None:
                fieldnames = reader.fieldnames

            for row in reader:
                if args.run is not None and str(row.get("run")) != str(args.run):
                    continue

                if args.dataset is not None and row.get("dataset") != args.dataset:
                    continue

                if args.network is not None and row.get("network") != args.network:
                    continue

                rows.append(row)

    if not rows:
        raise SystemExit("No matching summary rows found.")

    rows.sort(
        key=lambda r: (
            r.get("dataset", ""),
            r.get("network", ""),
            r.get("api", ""),
            scenario_number(r.get("scenario", "")),
            to_int(r.get("users")),
            to_int(r.get("run")),
        )
    )

    output_file.parent.mkdir(parents=True, exist_ok=True)

    with open(output_file, "w", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        writer.writerows(rows)

    print(f"Merged {len(rows)} rows.")
    print(f"Output written to: {output_file}")


if __name__ == "__main__":
    main()