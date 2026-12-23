# 变更记录

## V1.1（2026-12-23，tag exp4-final）

- 质量：修复 60 条 Checkstyle warning（NeedBraces 56、UnusedImports 3、ConstantName 1），`failOnViolation` 改为 `true`，0 违规才允许构建通过。
- 质量：JaCoCo 数据文件改到 `${java.io.tmpdir}/realrec-mall-jacoco.exec`，解决中文路径下报告被跳过的问题；全量门禁设为行 ≥ 80%、分支 ≥ 65%，`util` 包行 ≥ 80%、分支 ≥ 70%。
- 测试：用例 29 → 62，新增 `WebPagesIntegrationTest`（首页/列表/详情/登录/团队五模块/API）与 7 个服务单测；覆盖率行 44.3% → 95.6%，分支 33.4% → 81.5%。
- 修复：`team-recall.html` 迭代状态变量 `${finalTopStat.count}` 改为 `${rStat.count}`（缺陷 DF-09，此前 `/team/recall` 渲染 500）。
- 功能：A/B 指标从进程内 Map 改为 H2 表 `experiment_metric` 持久化，重启不归零（遗留 L-04）。
- 工具：新增复杂度统计 `scripts/softtest/complexity_report.py`、重复率统计 `scripts/softtest/duplication_check.py`。
- 文档：新增 `README.md`、`docs/操作手册.md`、`docs/ai-log/lab4-ai-log.md`。

## V1.0（2026-11-27 ~ 2026-11-29，实验四初稿）

- 可运行商城：首页推荐、商品列表/详情、行为埋点、收藏、登录注册。
- B 模块三路召回（CF/内容/热度）、融合排序、类目多样性、解释输出。
- 团队五模块演示页与 A/B 分组、模型上线切换。
- Docker 多阶段构建与 Railway 部署、健康检查。
- 6 个推荐服务单元测试、EditorConfig、EA 模型 7 张图。
