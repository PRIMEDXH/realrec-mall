#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""代码重复率检查：按 6 行滑动窗口统计 src/main/java 下的重复行占比。

做法：读取每个 Java 文件的代码行（去掉空行、注释行、package/import 行），
按“空白归一化后的 6 行窗口”计算哈希；同一窗口出现在两处及以上即视为重复，
把重复窗口覆盖的行去重后除以总代码行，得到行重复率。仅依赖标准库。

用法：
  python scripts/softtest/duplication_check.py
"""
import hashlib
import os
import sys

WINDOW = 6


def code_lines(path):
    lines = []
    in_block = False
    for raw in open(path, encoding="utf-8", errors="ignore"):
        s = raw.strip()
        if not s:
            continue
        if in_block:
            if "*/" in s:
                in_block = False
            continue
        if s.startswith("/*"):
            if "*/" not in s:
                in_block = True
            continue
        if s.startswith("//") or s.startswith("*") or s.startswith("package ") or s.startswith("import "):
            continue
        lines.append(" ".join(s.split()))
    return lines


def main(root):
    total = 0
    dup_lines = 0
    files = 0
    for dp, _, names in os.walk(root):
        for name in sorted(names):
            if not name.endswith(".java"):
                continue
            path = os.path.join(dp, name)
            lines = code_lines(path)
            if not lines:
                continue
            files += 1
            total += len(lines)
            seen = {}
            duplicated = set()
            for i in range(len(lines) - WINDOW + 1):
                key = hashlib.md5("\n".join(lines[i:i + WINDOW]).encode("utf-8")).hexdigest()
                if key in seen:
                    duplicated.update(range(seen[key], seen[key] + WINDOW))
                    duplicated.update(range(i, i + WINDOW))
                else:
                    seen[key] = i
            dup_lines += len(duplicated)
    rate = dup_lines / total if total else 0.0
    print(f"files={files} code_lines={total} duplicated_lines={dup_lines} rate={rate:.2%}")
    return 0


if __name__ == "__main__":
    base = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "src", "main", "java")
    sys.exit(main(os.path.normpath(base)))
