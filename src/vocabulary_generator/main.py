"""Entry point: `uv run vocab-gen` launches the Streamlit app."""
import subprocess
import sys
from pathlib import Path


def main() -> None:
    app = Path(__file__).parent / "ui" / "app.py"
    sys.exit(subprocess.call([sys.executable, "-m", "streamlit", "run", str(app)]))


if __name__ == "__main__":
    main()
