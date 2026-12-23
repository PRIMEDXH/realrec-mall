# 实验四 AI 辅助编码记录（lab4-ai-log）

- 模型：DeepSeek-V4.1-Flash（WorkBuddy AI 编程助手）
- 记录范围：2026-11-27 至 2026-12-23，本人负责的 B-召回排序（Web 后端）及质量整改
- 使用边界：AI 只用于生成骨架、补测试草稿、排查报错与文字压缩；算法规则、事务边界、断言口径、缺陷定性由本人确认，每条输出都经过实跑核验

## 一、编码与质量记录（五要素）

### AI-01 包结构与类骨架（2026-11-27）

- **用途**：按实验三类图生成 controller / service / repo / domain 分层骨架。
- **提示词要点**：给出实验三类图中的 `RecommendationService`、`Recommendation`、`RecommendationResult`、三个 Repository 与五类控制器；约束为 Java 21、构造器注入、不用 Lombok、不用字段注入、包名 `com.realrec.mall`。
- **原始输出**：生成空方法、`@Service`/`@RestController`/`@Repository` 注解与示例 Redis 配置类。
- **人工修订**：删除 Redis 示例类与未用依赖；类名、方法签名按项目实际重写；查询方法补 `@Transactional(readOnly = true)`；删除 AI 建议的 Lombok。
- **核验依据**：`mvn -q compile` 通过；对照实验三类图逐类核对，无多余类。

### AI-02 三路召回骨架（2026-11-27）

- **用途**：实现 CF、内容、热度三路召回。
- **提示词要点**：输入商品列表与行为列表，输出 `Map<Long, Double>`；要求时间衰减、排除已交互商品、三路得分可解释。
- **原始输出**：三个循环累计方法，未做共同商品门槛，未做归一化，CF 把当前商品本身算进候选。
- **人工修订**：补共同商品门槛 `minShared=2`、候选不足再降为 1；排除已交互商品；时间衰减改为 `exp(-minutes/(60*24*7))`；三路按最大值归一化；拆出 `accumulateCf`、`buildContent`、`buildHot`。
- **核验依据**：`RecommendationServiceTest` 6 个用例与 `RecommendationServiceMockitoTest` 3 个用例通过；冷启动、去重、类目多样性行为符合实验三设计。

### AI-03 首页模板（2026-11-28）

- **用途**：Thymeleaf 商品卡、推荐区块与“换一批”链接。
- **提示词要点**：沿用现有 CSS 类名；商品卡展示名称、价格、匹配度、推荐理由；空理由保留占位。
- **原始输出**：在同一元素上同时写 `th:each` 与 `th:replace`，页面报变量未定义。
- **人工修订**：用 `th:block` 包裹后再替换；补理由判空与占位（缺陷 DF-01、DF-03）。
- **核验依据**：浏览器打开首页、截图核对；集成测试 W1 渲染首页返回 200。

### AI-04 团队五模块（2026-11-28）

- **用途**：五个角色页与 A/B、模型联动。
- **提示词要点**：按 `TeamRoster` 的 A~E 分工生成页面与控制器骨架；页面要能操作分桶切换、模型上线、场景切换。
- **原始输出**：页面结构可用，但把 E 角色姓名识别成“黄艺轩”，模型上线后未处理当前会话分组。
- **人工修订**：姓名改回曹亦轩；团队页数据改为真实查询；上线模型后把 session 切到 A 组（缺陷 DF-06）；删除未使用的 `HashMap` 导入。
- **核验依据**：集成测试 W2 覆盖 `/team` 及五个子页；`screenshots/lab4/02-team.png`。

### AI-05 部署配置（2026-11-28）

- **用途**：多阶段 Dockerfile、健康检查、512 MB 免费实例参数。
- **提示词要点**：Spring Boot 3.3.5 + Java 21 多阶段构建；平台注入 `PORT`；给出低内存 JVM 参数。
- **原始输出**：端口写死 8080，`-Xmx320m`，未提 GC 选择。
- **人工修订**：端口改读 `${PORT}`；堆压到 `-Xmx224m` 并改 SerialGC（缺陷 DF-05）；补 `/health` 控制器。
- **核验依据**：本机 `curl /health` 返回 UP；Railway 免费实例启动成功。

### AI-06 单元测试（2026-11-29）

- **用途**：为推荐服务生成 JUnit 5 用例。
- **提示词要点**：覆盖冷启动、已交互过滤、解释字段、类目多样性、热门列表、偏好标签；不依赖具体商品名。
- **原始输出**：测试骨架直接连本地文件库，断言写死商品名。
- **人工修订**：新增 `application-test.yml` 使用 H2 内存库；断言改为结构与范围断言；整理为 6 个用例。
- **核验依据**：`mvn test` 6/6 通过，耗时约 12 秒。

### AI-07 Checkstyle 整改（2026-12-23）

- **用途**：修复 60 条 Checkstyle warning 并开启阻断。
- **提示词要点**：逐类给出 NeedBraces、UnusedImports、ConstantName 的最小改法，要求不改变行为；说明单行 if 改多行后的格式。
- **原始输出**：60 处逐条改法：单行 `if/else` 加花括号、删除 3 个无用导入、`log` 改 `LOG`。
- **人工修订**：按文件逐个应用；对 `RecommendationService` 用脚本替换 18 处单行 `if`；把 `pom.xml` 的 `failOnViolation` 改为 `true`；逐行复核没有改变条件与返回值。
- **核验依据**：`mvn validate` 输出 `You have 0 Checkstyle violations`；`mvn clean verify` 62 个测试全过。

### AI-08 补测试与覆盖率（2026-12-23）

- **用途**：按 JaCoCo 缺口补页面集成测试与服务单测。
- **提示词要点**：给出当前各类行/分支缺口；为 `HomeController`、`ProductController`、`TeamController`、`AuthController` 写 MockMvc 集成测试；为 `UserService`、`BehaviorService`、`ProductService`、`ExperimentMetricsService`、`ServingConfigService`、`UserInsightService`、`TeamRoster` 写 Mockito 单测；目标行 ≥ 80%、分支 ≥ 65%。
- **原始输出**：`WebPagesIntegrationTest` 与 7 个服务单测草稿，含部分错误期望（如把“咖啡”只匹配到一个商品）。
- **人工修订**：首次运行发现 `/team/recall` 模板 `${finalTopStat.count}` 写错（迭代变量是 `r`，状态变量应为 `rStat`），页面 500，已修为 `${rStat.count}` 并记为缺陷 DF-09；修正 2 处断言；把 `ExperimentMetricsService` 的 mock 改为持久化仓库；集成测试共用一个 Spring 上下文控制耗时。
- **核验依据**：62 个用例通过；覆盖率行 95.6%、分支 81.5%；`mvn verify` 门禁通过。

### AI-09 A/B 指标落库（2026-12-23）

- **用途**：把 `ExperimentMetricsService` 从进程内 `ConcurrentHashMap` 改为 H2 持久化（遗留 L-04）。
- **提示词要点**：保持 `recordExposure/recordClick/exposures/clicks/ctr` 签名不变；新增 JPA 实体与仓库；单实例并发安全；重启不归零。
- **原始输出**：`ExperimentMetric` 实体、`ExperimentMetricRepository`、`synchronized` 读改写方案。
- **人工修订**：`model_key` 加唯一约束；空键与 null 直接返回；补 `reset()`；补 `ExperimentMetricsServiceTest` 4 个用例；在报告与操作手册中说明多实例部署需改数据库原子累加。
- **核验依据**：集成测试 W3 登录后曝光/点击入库；`mvn verify` 通过。

### AI-10 报告与图表整理（2026-12-23）

- **用途**：按 V3.0 九节骨架整理终稿，统一术语、图注与表格措辞。
- **提示词要点**：给出九节骨架、初稿与终稿对比表要求、图注格式“绘制：EA 17 手工绘制・源文件 model/RealRec-lab4.qea”、禁止出现出图命令与 DDL。
- **原始输出**：章节骨架、措辞压缩建议、若干过渡句。
- **人工修订**：所有数字以本机实跑结果为准；删除“图表复现”整节；统一项目名为“实时推荐平台系统”；逐条核对表号、图号与正文引用；重写反思与自评依据。
- **核验依据**：PDF 构建后逐页检查目录页码、图表索引、分页与 Markdown 残留。

## 二、四件材料对照

| 记录 | 提示与上下文 | 原始输出 | 人工修订 | 核验依据 |
| --- | --- | --- | --- | --- |
| AI-01 | 实验三类图元素清单 + 技术栈约束 | 分层骨架与注解 | 删 Redis、改类名、补事务注解 | `mvn compile`；类图核对 |
| AI-02 | 三路召回输入输出 + 衰减要求 | 三个累计循环 | 门槛、排除自身、归一化、拆方法 | 9 个推荐用例通过 |
| AI-03 | 首页区块与 CSS 类名 | 冲突的 Thymeleaf 属性 | `th:block` 包裹、判空 | 首页截图；W1 |
| AI-04 | 分工表与五模块入口 | 页面/控制器骨架 | 姓名修正、真实数据、切分组 | W2；团队页截图 |
| AI-05 | 部署平台与内存限制 | Dockerfile 草稿 | 端口变量、224 MB、SerialGC | `/health`；云端 200 |
| AI-06 | 推荐服务公开方法与场景 | 测试骨架 | 内存库 profile、结构断言 | 6/6 通过 |
| AI-07 | 60 条 Checkstyle 明细 | 逐条改法 | 脚本批量改、开阻断 | 0 violations；62 用例 |
| AI-08 | JaCoCo 缺口表与目标阈值 | 集成测试与单测草稿 | 修模板缺陷、修断言、控上下文 | 95.6% / 81.5%；门禁通过 |
| AI-09 | 现有服务签名与持久化要求 | 实体 + 仓库 + synchronized | 唯一约束、空键、reset、单测 | W3；`mvn verify` |
| AI-10 | V3.0 要求与初稿 | 章节骨架与措辞 | 数据实跑核对、删复现命令、重编号 | PDF 逐页检查 |

## 三、未采纳与声明

1. AI 曾建议给 `RecommendationService` 加缓存注解（`@Cacheable`）提升首页速度，未采纳：当前数据量为 60 商品 / 40 用户，实测单次推荐在毫秒级，引入缓存会带来失效与一致性成本，收益不成立。
2. AI 曾建议把 Checkstyle 的 `NeedBraces` 关闭以快速清零，未采纳：规则本身合理，应改代码而不是改规则。
3. 算法规则、阈值、测试断言、缺陷定性与最终提交内容均由本人确认；AI 输出没有未经核验直接进入仓库的片段。
