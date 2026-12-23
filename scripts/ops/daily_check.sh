#!/usr/bin/env bash
# 每日全量巡检：全量单测 + 覆盖率门禁 + 静态扫描 + 推荐接口冒烟
# 建议注册到 cron / Windows 计划任务；本机为手工触发一次，日志留存在 logs/daily
set -euo pipefail
cd "$(dirname "$0")/../.."
LOG_DIR="logs/daily"
mkdir -p "$LOG_DIR"
STAMP=$(date +%Y%m%d-%H%M%S)

echo "[1/3] 全量单测与覆盖率门禁"
mvn -B -o clean verify | tee "$LOG_DIR/verify-$STAMP.log"

echo "[2/3] 静态扫描"
mvn -B -o checkstyle:check | tee "$LOG_DIR/checkstyle-$STAMP.log"

echo "[3/3] 推荐接口冒烟（应用需已在 8081 端口启动 perf profile）"
CODE=$(curl -s -o /dev/null -w "%{http_code}" --max-time 10 "http://127.0.0.1:8081/api/recommendations?limit=12")
echo "smoke status=$CODE" | tee "$LOG_DIR/smoke-$STAMP.log"
if [ "$CODE" != "200" ]; then
  echo "冒烟失败：/api/recommendations 返回 $CODE" >&2
  exit 1
fi
echo "每日巡检完成：$STAMP"
