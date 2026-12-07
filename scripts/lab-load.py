#!/usr/bin/env python3
"""Bounded HTTP smoke load for the sentiment namespace in a disposable lab."""
import argparse
import concurrent.futures
import http.client
import json
import math
import threading
import time

HOST = "sentiment-api.sentiment.svc.cluster.local"
PATH = "/api/sentiment?text=excellent"


def args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--seconds", type=int, default=60, choices=range(10, 181),
                        metavar="10..180")
    parser.add_argument("--workers", type=int, default=12, choices=range(1, 25),
                        metavar="1..24")
    parser.add_argument("--rps", type=int, default=500, choices=range(1, 2001),
                        metavar="1..2000")
    return parser.parse_args()


def main():
    options = args()
    origin = time.monotonic()
    stop = threading.Event()

    def run(worker):
        successes = failures = 0
        interval = options.workers / options.rps
        next_at = origin + worker / options.rps
        while next_at < origin + options.seconds and not stop.is_set():
            if stop.wait(max(0.0, next_at - time.monotonic())):
                break
            if time.monotonic() >= origin + options.seconds:
                break
            conn = http.client.HTTPConnection(HOST, timeout=2)
            try:
                conn.request("GET", PATH, headers={"Connection": "close"})
                res = conn.getresponse()
                body = res.read(4096)
                if res.status == 200 and json.loads(body) == {"sentiment": "positive"}:
                    successes += 1
                else:
                    failures += 1
            except (OSError, ValueError, http.client.HTTPException):
                failures += 1
            finally:
                conn.close()
            if failures >= 20 and failures > (successes + failures) * 0.2:
                stop.set()
            # No catch-up burst after slow responses.
            next_at = max(next_at + interval, time.monotonic())
        return successes, failures

    with concurrent.futures.ThreadPoolExecutor(max_workers=options.workers) as pool:
        counts = list(pool.map(run, range(options.workers)))
    successes = sum(x[0] for x in counts)
    failures = sum(x[1] for x in counts)
    elapsed = time.monotonic() - origin
    print(json.dumps({"target": HOST + PATH, "elapsed_s": round(elapsed, 2),
                      "workers": options.workers, "max_rps": options.rps,
                      "http_ok": successes, "http_failed": failures,
                      "http_ok_rps": round(successes / elapsed, 1),
                      "stopped_for_errors": stop.is_set()}, sort_keys=True))
    return 1 if not successes or failures > math.ceil((successes + failures) * 0.05) else 0


if __name__ == "__main__":
    raise SystemExit(main())
