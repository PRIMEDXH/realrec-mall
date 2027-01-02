# RealRec Mall（实时推荐平台系统 · 实验四/实验五实现）

课程《软件工程基础》项目 P12「实时推荐平台系统」的 Java Web 实现，对应实验四软件系统编码与实验五软件系统测试与部署。本人（都宣浩，2024210531）负责 **B-召回排序（Web 后端）**：三路召回、融合排序、解释输出，以及首页、详情页、团队演示页的接入。

## 技术栈

- Java 21 + Spring Boot 3.3.5（Web、Thymeleaf、Data JPA、Validation）
- H2 文件库 `./data/realrec`（零安装，`ddl-auto=update` 自动建表）
- BCrypt 密码编码（`spring-security-crypto`）
- Maven 构建，Docker 多阶段镜像；GitHub Actions 构建镜像并推送 GHCR，已部署到 Sealos 国内节点
- 测试：JUnit 5 + Mockito + MockMvc + JaCoCo 0.8.12 + Checkstyle 3.6.0

## 快速开始

```powershell
# 运行测试、覆盖率门禁与静态检查（推荐先跑这一步）
mvn -B clean verify

# 打包并启动
mvn -DskipTests package
java -jar target/realrec-mall-1.0.0.jar

# 浏览器打开 http://localhost:8080 ，演示账号 demo / demo123
```

健康检查：`GET /health` 返回 `{"status":"UP"}`。

## 目录结构

```
realrec-mall/
├── pom.xml                      Maven 构建与质量门禁配置
├── config/checkstyle.xml        Checkstyle 规则（0 违规才允许构建通过）
├── src/main/java/com/realrec/mall/
│   ├── config/                  DataSeeder 种子数据、密码编码器
│   ├── domain/                  User、Product、Behavior、BehaviorType、ExperimentMetric
│   ├── repo/                    Spring Data JPA 接口
│   ├── service/                 RecommendationService、UserService、BehaviorService 等
│   ├── util/                    DateUtils 日期工具
│   └── web/                     Home/Product/Team/Auth/Api/Health 控制器
├── src/main/resources/
│   ├── templates/               Thymeleaf 页面（首页、列表、详情、我的、团队五模块）
│   └── static/                  CSS / JS
├── src/test/java/               76 个用例（单元、Mockito、MockMvc、页面集成、越权/边界、并发）
├── scripts/softtest/            复杂度、重复率、增量覆盖率脚本
├── scripts/perf/                标准库压测脚本 load_test.py（api / home / recall 并发梯度）
├── scripts/ops/                 健康巡检 health_watch.py 与每日巡检 daily_check.sh
├── docs/操作手册.md             运行、演示与质量命令手册
├── docs/部署指南.md             Sealos 部署、运维、回滚与备份步骤
├── docs/ai-log/lab4-ai-log.md   AI 辅助编码与审查记录
├── docs/ai-log/lab5-ai-log.md   实验五测试、缺陷修复与性能优化 AI 记录
├── docs/evidence/lab5/          实验五证据：验证日志、压测数据、监控日志、性能对比图
└── CHANGELOG.md                 版本变更记录
```

## 质量门禁

`mvn -B clean verify` 依次执行：

| 环节 | 工具 | 规则 |
| --- | --- | --- |
| 静态检查 | Checkstyle 3.6.0 | `config/checkstyle.xml`，0 warning 才通过（`failOnViolation=true`） |
| 单元/集成测试 | JUnit 5 + Mockito + MockMvc | 76 个用例全部通过（行覆盖 95.5%、分支 82.9%） |
| 覆盖率门禁 | JaCoCo 0.8.12 | 全项目行 ≥ 80%、分支 ≥ 65%；`util` 包行 ≥ 80%、分支 ≥ 70% |
| 覆盖率报告 | JaCoCo | `target/site/jacoco/index.html`（数据文件在系统临时目录 `realrec-mall-jacoco.exec`，规避中文路径写入问题） |
| 持续集成 | GitHub Actions | `.github/workflows/ci.yml`，push / PR 到 `main` 自动执行 `mvn -B clean verify` 并上传报告 |

> 本地项目路径含中文时，JaCoCo agent 无法写出工程目录下的 exec 文件，因此 `pom.xml` 把 `destFile` / `dataFile` 统一指向 `${java.io.tmpdir}/realrec-mall-jacoco.exec`，Windows 本机与 Linux CI 均可生成报告。

## 文档

- 操作手册：[docs/操作手册.md](docs/操作手册.md)
- 部署指南：[docs/部署指南.md](docs/部署指南.md)
- 实验五证据：[docs/evidence/lab5/](docs/evidence/lab5/)
- AI 辅助编码记录：[docs/ai-log/lab4-ai-log.md](docs/ai-log/lab4-ai-log.md)、[docs/ai-log/lab5-ai-log.md](docs/ai-log/lab5-ai-log.md)
- 变更记录：[CHANGELOG.md](CHANGELOG.md)

## 小组分工

| 角色 | 姓名（学号） | 业务 | 演示入口 |
| --- | --- | --- | --- |
| A | 陈威州（2024210528） | 特征工程 | `/team/features` |
| B | 都宣浩（2024210531） | 召回排序 | `/team/recall` |
| C | 陈子晗（2024210529） | A/B 实验 | `/team/experiment` |
| D | 潘佳明（2024210577） | 移动推荐 | `/team/mobile` |
| E | 曹亦轩（2024210523） | 模型管理 | `/team/models` |
