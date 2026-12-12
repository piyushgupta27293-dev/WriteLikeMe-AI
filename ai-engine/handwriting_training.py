import argparse
from pathlib import Path

from handwriting_model import HandwritingModel


def main():
    parser = argparse.ArgumentParser(description="Training entry point for a future handwriting model.")
    parser.add_argument("--sample", type=Path, required=True, help="Path to a labeled handwriting sample")
    args = parser.parse_args()
    if not args.sample.is_file():
        parser.error(f"Sample file does not exist: {args.sample}")
    HandwritingModel().train(args.sample)


if __name__ == "__main__":
    main()
