#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""圈复杂度统计：读取 JaCoCo XML 报告，汇总类级与方法级复杂度并列出 TopN。

用法：
  python scripts/softtest/complexity_report.py target/site/jacoco/jacoco.xml
"""
import sys
import xml.etree.ElementTree as ET


def counter(elem, name):
    for c in elem.findall("counter"):
        if c.get("type") == name:
            return int(c.get("missed")) + int(c.get("covered"))
    return 0


def main(xml_path):
    root = ET.parse(xml_path).getroot()
    methods = []
    class_total = 0
    class_missed = 0
    for pkg in root.findall("package"):
        for cls in pkg.findall("class"):
            short = cls.get("name").split("/")[-1]
            class_total += counter(cls, "COMPLEXITY")
            for m in cls.findall("method"):
                cx = counter(m, "COMPLEXITY")
                methods.append((cx, short, m.get("name"), int(m.get("line", 0))))
            for c in cls.findall("counter"):
                if c.get("type") == "COMPLEXITY":
                    class_missed += int(c.get("missed"))
    methods.sort(key=lambda x: (-x[0], x[1], x[2]))
    total = sum(m[0] for m in methods)
    print(f"classes={len(set(m[1] for m in methods))} methods={len(methods)} "
          f"total_complexity={class_total} uncovered_complexity={class_missed} "
          f"avg_per_method={total / len(methods):.2f}")
    print("top_methods:")
    for cx, cls, name, line in methods[:12]:
        print(f"  {cx:3d}  {cls}.{name} (line {line})")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "target/site/jacoco/jacoco.xml"))
