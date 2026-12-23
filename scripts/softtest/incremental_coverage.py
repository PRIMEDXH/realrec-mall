#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""增量覆盖率统计：从 JaCoCo XML 报告计算指定变更类的行/分支覆盖率。

JaCoCo 原生只提供全量覆盖率，增量口径按“本次变更类清单”从 XML 汇总，
清单来源为 git diff --name-only 的 java 文件（本作业变更类为 DateUtils）。

用法：
  python scripts/softtest/incremental_coverage.py target/site/jacoco/jacoco.xml \
      com/realrec/mall/util/DateUtils
"""
import sys
import xml.etree.ElementTree as ET


def calc(xml_path, class_names):
    tree = ET.parse(xml_path)
    root = tree.getroot()
    rows = []
    for pkg in root.findall("package"):
        for cls in pkg.findall("class"):
            full = cls.get("name")
            if full not in class_names:
                continue
            counters = {c.get("type"): (int(c.get("missed")), int(c.get("covered")))
                        for c in cls.findall("counter")}
            line_m, line_c = counters.get("LINE", (0, 0))
            branch_m, branch_c = counters.get("BRANCH", (0, 0))
            rows.append({
                "class": full,
                "line_missed": line_m,
                "line_covered": line_c,
                "line_ratio": line_c / (line_m + line_c) if line_m + line_c else 0.0,
                "branch_missed": branch_m,
                "branch_covered": branch_c,
                "branch_ratio": branch_c / (branch_m + branch_c) if branch_m + branch_c else 0.0,
            })
    return rows


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 2
    xml_path = sys.argv[1]
    class_names = set(sys.argv[2:])
    rows = calc(xml_path, class_names)
    if not rows:
        print("未在报告中找到指定类：", ", ".join(class_names))
        return 1
    total_line_m = sum(r["line_missed"] for r in rows)
    total_line_c = sum(r["line_covered"] for r in rows)
    total_branch_m = sum(r["branch_missed"] for r in rows)
    total_branch_c = sum(r["branch_covered"] for r in rows)
    print("增量类数:", len(rows))
    for r in rows:
        print(f"{r['class']}: 行 {r['line_covered']}/{r['line_missed'] + r['line_covered']} "
              f"= {r['line_ratio']:.2%}; 分支 {r['branch_covered']}/{r['branch_missed'] + r['branch_covered']} "
              f"= {r['branch_ratio']:.2%}")
    line_ratio = total_line_c / (total_line_m + total_line_c) if total_line_m + total_line_c else 0.0
    branch_ratio = total_branch_c / (total_branch_m + total_branch_c) if total_branch_m + total_branch_c else 0.0
    print(f"增量行覆盖率: {line_ratio:.2%}（门槛 85%）-> {'通过' if line_ratio >= 0.85 else '不通过'}")
    print(f"增量分支覆盖率: {branch_ratio:.2%}（门槛 70%）-> {'通过' if branch_ratio >= 0.70 else '不通过'}")
    return 0 if line_ratio >= 0.85 and branch_ratio >= 0.70 else 1


if __name__ == "__main__":
    sys.exit(main())
