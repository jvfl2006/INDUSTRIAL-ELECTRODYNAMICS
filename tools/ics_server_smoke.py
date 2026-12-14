#!/usr/bin/env python3
"""Bounded Forge dedicated-server startup smoke with immediate cleanup on ready.

The smoke is NOT a substitute for player login, gameplay simulation or
client shaders. It proves that a real local dedicated Forge instance reaches
the ready message with the installed mods, without letting it idle for the
entire 220-second timeout after successful boot.
"""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import re
import signal
import subprocess
import sys
import time

PATTERN = re.compile(r'(?:Done \(|For help, type ["\x27]help)', re.I)


def stop(proc: subprocess.Popen) -> None:
    if proc.poll() is not None:
        return
    try:
        os.killpg(proc.pid, signal.SIGTERM)
    except ProcessLookupError:
        return
    try:
        proc.wait(timeout=8)
    except subprocess.TimeoutExpired:
        try:
            os.killpg(proc.pid, signal.SIGKILL)
        except ProcessLookupError:
            pass
        proc.wait(timeout=5)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--mode", choices=("ied", "hbm"), required=True)
    parser.add_argument("--timeout", type=int, default=220)
    options = parser.parse_args()
    logfile = Path("/tmp/ied-hbm.log" if options.mode == "hbm" else "/tmp/ied-alone.log")
    deadline = time.monotonic() + options.timeout
    ready = False
    combined = ""
    with logfile.open("wb") as log:
        process = subprocess.Popen(
            ["gradle", "--no-daemon", "--console=plain", "runServer"],
            stdout=log, stderr=subprocess.STDOUT,
            start_new_session=True,
        )
        try:
            while time.monotonic() < deadline:
                log.flush()
                combined = logfile.read_text(encoding="utf-8", errors="replace")
                if PATTERN.search(combined):
                    ready = True
                    break
                if process.poll() is not None:
                    break
                time.sleep(2)
        finally:
            stop(process)
    combined = logfile.read_text(encoding="utf-8", errors="replace")
    if not ready:
        print(f"IED-ICS {options.mode} server did not reach ready state.", file=sys.stderr)
        print("\n".join(combined.splitlines()[-85:]), file=sys.stderr)
        return 1
    if options.mode == "hbm" and not re.search(r'hbm_m|HBM.s Nuclear Tech', combined, re.I):
        print("HBM installation not observed in server boot log.", file=sys.stderr)
        print("\n".join(combined.splitlines()[-65:]), file=sys.stderr)
        return 1
    print(f"IED-ICS {options.mode} dedicated server reached ready state.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
