#!/usr/bin/env python3
"""realrec-mall 实验五性能测试脚本（仅依赖 Python 标准库）。

用法：
  python scripts/perf/load_test.py --url http://127.0.0.1:8090 --out docs/evidence/lab5/perf.json
  python scripts/perf/load_test.py --url http://127.0.0.1:8090 --scenarios api --out perf-api.json

场景：
  api     GET /api/recommendations?limit=8   推荐接口（B 模块核心链路）
  home    GET /                              首页 HTML（含曝光计数）
  recall  GET /team/recall                   召回排序演示页（60 候选）
每个场景按并发梯度依次压测，输出请求数、吞吐、P50/P95/P99、错误率。
"""
import argparse
import http.client
import json
import time
import urllib.parse


def percentile(values, pct):
    if not values:
        return 0.0
    ordered = sorted(values)
    if len(ordered) == 1:
        return ordered[0]
    rank = (len(ordered) - 1) * pct / 100.0
    low = int(rank)
    high = min(low + 1, len(ordered) - 1)
    return ordered[low] + (ordered[high] - ordered[low]) * (rank - low)


def one_request(conn, path):
    t0 = time.perf_counter()
    conn.request("GET", path, headers={"Connection": "keep-alive", "User-Agent": "realrec-lab5-loadtest"})
    resp = conn.getresponse()
    body = resp.read()
    cost_ms = (time.perf_counter() - t0) * 1000.0
    return resp.status, cost_ms, len(body)


def worker(host, port, path, duration, slot, results, stop_after):
    conn = http.client.HTTPConnection(host, port, timeout=10)
    latencies = []
    errors = 0
    attempts = 0
    statuses = {}
    while time.perf_counter() < stop_after:
        attempts += 1
        try:
            status, cost_ms, _ = one_request(conn, path)
            statuses[str(status)] = statuses.get(str(status), 0) + 1
            latencies.append(cost_ms)
            if status >= 400:
                errors += 1
        except Exception:
            errors += 1
            try:
                conn.close()
            except Exception:
                pass
            conn = http.client.HTTPConnection(host, port, timeout=10)
    try:
        conn.close()
    except Exception:
        pass
    results[slot] = {"latencies": latencies, "errors": errors, "attempts": attempts, "statuses": statuses}


def run_scenario(base, path, concurrency, duration, warmup=2.0):
    parsed = urllib.parse.urlparse(base)
    host = parsed.hostname
    port = parsed.port or 80
    # 预热：单连接顺序请求，避免冷 JIT 与首次建连污染结果
    try:
        warm_conn = http.client.HTTPConnection(host, port, timeout=10)
        warm_end = time.perf_counter() + warmup
        while time.perf_counter() < warm_end:
            one_request(warm_conn, path)
        warm_conn.close()
    except Exception:
        pass

    results = [None] * concurrency
    start = time.perf_counter()
    stop_after = start + duration
    import threading
    threads = []
    for i in range(concurrency):
        t = threading.Thread(target=worker, args=(host, port, path, duration, i, results, stop_after))
        t.start()
        threads.append(t)
    for t in threads:
        t.join()
    elapsed = time.perf_counter() - start

    latencies = []
    errors = 0
    attempts = 0
    statuses = {}
    for r in results:
        latencies.extend(r["latencies"])
        errors += r["errors"]
        attempts += r["attempts"]
        for k, v in r["statuses"].items():
            statuses[k] = statuses.get(k, 0) + v

    return {
        "path": path,
        "concurrency": concurrency,
        "duration_s": round(elapsed, 2),
        "requests": attempts,
        "success": attempts - errors,
        "errors": errors,
        "error_rate_pct": round(errors * 100.0 / attempts, 2) if attempts else 0.0,
        "rps": round(attempts / elapsed, 1) if elapsed > 0 else 0.0,
        "avg_ms": round(sum(latencies) / len(latencies), 1) if latencies else 0.0,
        "p50_ms": round(percentile(latencies, 50), 1),
        "p95_ms": round(percentile(latencies, 95), 1),
        "p99_ms": round(percentile(latencies, 99), 1),
        "max_ms": round(max(latencies), 1) if latencies else 0.0,
        "statuses": statuses,
    }


SCENARIOS = {
    "api": ("/api/recommendations?limit=8", [1, 10, 25, 50]),
    "home": ("/", [1, 10, 25]),
    "recall": ("/team/recall", [1, 10, 25]),
}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--url", default="http://127.0.0.1:8090")
    parser.add_argument("--scenarios", default="api,home,recall")
    parser.add_argument("--duration", type=float, default=8.0)
    parser.add_argument("--warmup", type=float, default=2.0)
    parser.add_argument("--out", default="")
    parser.add_argument("--label", default="")
    args = parser.parse_args()

    report = {"url": args.url, "label": args.label, "duration_s": args.duration, "results": []}
    print(f"target={args.url} duration={args.duration}s label={args.label}")
    print(f"{'scenario':<22}{'conc':>5}{'reqs':>8}{'rps':>8}{'avg':>8}{'p50':>8}{'p95':>8}{'p99':>8}{'max':>8}{'err%':>7}")
    for name in [s.strip() for s in args.scenarios.split(",") if s.strip()]:
        path, levels = SCENARIOS[name]
        for conc in levels:
            res = run_scenario(args.url, path, conc, args.duration, args.warmup)
            res["scenario"] = name
            report["results"].append(res)
            print(f"{name + ' c=' + str(conc):<22}{conc:>5}{res['requests']:>8}{res['rps']:>8.1f}"
                  f"{res['avg_ms']:>8.1f}{res['p50_ms']:>8.1f}{res['p95_ms']:>8.1f}{res['p99_ms']:>8.1f}"
                  f"{res['max_ms']:>8.1f}{res['error_rate_pct']:>7.2f}")
    if args.out:
        with open(args.out, "w", encoding="utf-8") as fh:
            json.dump(report, fh, ensure_ascii=False, indent=2)
        print("written:", args.out)


if __name__ == "__main__":
    main()
