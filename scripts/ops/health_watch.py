#!/usr/bin/env python3
"""realrec-mall 健康巡检脚本（仅依赖 Python 标准库）。

用法：
  python scripts/ops/health_watch.py --base http://127.0.0.1:8090 --count 15 --interval 2 \
      --pages /,/team/recall,/team/experiment --log docs/evidence/lab5/monitor.log

每轮检查 /health 与指定页面，写入带时间戳的日志行；连续失败达到阈值时以非零码退出，
可直接接入 cron / Windows 计划任务 / 云监控探活。
"""
import argparse
import datetime
import http.client
import sys
import time
import urllib.parse


def probe(host, port, path, timeout=5):
    t0 = time.perf_counter()
    conn = http.client.HTTPConnection(host, port, timeout=timeout)
    try:
        conn.request("GET", path, headers={"User-Agent": "realrec-health-watch"})
        resp = conn.getresponse()
        body = resp.read()
        cost = (time.perf_counter() - t0) * 1000.0
        return resp.status, cost, body
    except Exception as exc:  # 网络错误按 000 记录
        cost = (time.perf_counter() - t0) * 1000.0
        return 0, cost, str(exc).encode("utf-8", "ignore")
    finally:
        try:
            conn.close()
        except Exception:
            pass


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="http://127.0.0.1:8090")
    parser.add_argument("--count", type=int, default=10, help="巡检轮数，0 表示持续运行")
    parser.add_argument("--interval", type=float, default=2.0)
    parser.add_argument("--pages", default="/,/team/recall,/team/experiment")
    parser.add_argument("--log", default="")
    parser.add_argument("--fail-threshold", type=int, default=3)
    args = parser.parse_args()

    parsed = urllib.parse.urlparse(args.base)
    host = parsed.hostname
    port = parsed.port or 80
    pages = [p.strip() for p in args.pages.split(",") if p.strip()]
    lines = []

    def emit(line):
        print(line, flush=True)
        lines.append(line)
        if args.log:
            with open(args.log, "a", encoding="utf-8") as fh:
                fh.write(line + "\n")

    emit(f"# health_watch start base={args.base} interval={args.interval}s pages={','.join(pages)}")
    consecutive_fail = 0
    round_no = 0
    while args.count == 0 or round_no < args.count:
        round_no += 1
        stamp = datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        status, cost, body = probe(host, port, "/health")
        health_ok = status == 200 and b'"UP"' in body
        detail = []
        all_ok = health_ok
        for page in pages:
            p_status, p_cost, _ = probe(host, port, page)
            detail.append(f"{page}={p_status}({p_cost:.0f}ms)")
            if p_status != 200:
                all_ok = False
        flag = "OK" if all_ok else "ALERT"
        emit(f"{stamp} round={round_no} health={status}({cost:.1f}ms) {' '.join(detail)} -> {flag}")
        if all_ok:
            consecutive_fail = 0
        else:
            consecutive_fail += 1
            if consecutive_fail >= args.fail_threshold:
                emit(f"{stamp} consecutive_failures={consecutive_fail} threshold={args.fail_threshold} -> EXIT 1")
                sys.exit(1)
        if args.count == 0 or round_no < args.count:
            time.sleep(args.interval)
    emit(f"# health_watch done rounds={round_no} alerts=0")


if __name__ == "__main__":
    main()
