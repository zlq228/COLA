# COLA / DDD 古法编程实战总方案（三项目递进 · 全分层与全子包覆盖）

> **文档定位**：本文件是跨项目、跨阶段的总纲领与执行路线图，暂存于 `cola-samples/craftsman/docs/`，后续拉取新开源电商仓库时可直接迁移复用。每个具体需求的详细 PRD、个人技术方案（RFC）与 Code Review 复盘，将在开工时按需求编号单独建立子文档沉淀。
>
> **最后更新**：2026-12-13

---

## 一、背景与核心目标

### 1.1 当前学习基线
在此前的学习阶段中，已经完成了理论体系搭建、源码初读与题库自测，核心前置资料均位于本仓库根目录：
- 系统理论与源码对照：[COLA-DDD-保姆级学习指南.md](../../../COLA-DDD-保姆级学习指南.md)
- 互动训练与 10 关题库（含全量包图鉴与第 10 关实战原型）：[cola-ddd-trainer.html](../../../cola-ddd-trainer.html)
- 个人薄弱点与卡点台账（`#01` ~ `#15`）：[COLA-DDD-薄弱点与补题清单.md](../../../COLA-DDD-薄弱点与补题清单.md)

通过刷题与复盘，已经“看懂了” COLA 五层职责和依赖倒置，但暴露出一个核心瓶颈：**从“看懂/做对选择题”到“面对真实存量工程，能自己拆解需求、找准落点并亲手敲出来”之间还隔着一层窗户纸**。尤其集中在以下实战薄弱项：
- `#02` 值对象（VO）建模、不可变整体替换与持久化拍平；
- `#08` `adapter/mq`、`adapter/job`、`adapter/rpc` 与 `app/event/handler` 的边界；
- `#09` 复杂易变业务规则归 `domain`、业务归属校验 vs 查库判空 vs 幂等防重；
- `#10` 规则链 4 件套（`Context` + `Rule` + 小规则类 + `CompositeRule`）闭眼手写落地；
- `#11` 各类 `Convertor` / `Assembler` 按依赖方向归层；
- `#12` CQRS 写走 `domain`、读走 `QryExe` 直调 `Mapper`；
- `#13` ~ `#15` 领域事件与 MQ 载体边界、Spring `AFTER_COMMIT` 事务事件防串台、跨微服务 `client.jar` 契约与 `@DubboService` / `@DubboReference` 归层。

### 1.2 本阶段核心目标
用**“古法编程（全程手敲核心业务代码，拒绝 AI 一键代写）”**模拟**“新人入职接手完整存量项目”**的真实大厂研发闭环，刻意练出 4 项硬能力：
1. **读存量顺链路能力**：面对陌生多模块仓库，快速理清现有相似功能从 `adapter → client → app → domain ↔ infrastructure` 的完整调用链；
2. **需求拆解与写技术方案（RFC）能力**：动手前能产出清晰的类清单、包落点、事务边界、异常分级与测试用例；
3. **分层肌肉记忆与全包实战能力**：覆盖 COLA 五层及真实大厂高频子包，不再写回传统 MVC 贫血大杂烩；
4. **测试驱动验证能力**：写完 `domain` 先跑 0.1 秒纯内存单测，再完成端到端集成测试与 `mvn test` 验收。

---

## 二、实战方法论与协作纪律

### 2.1 角色分工（防止 AI 越俎代庖废掉手感）
- **你（新入职后端研发）**：唯一编写业务代码与测试代码的人。独立阅读存量代码、输出技术方案、手敲每一层代码并跑通本地测试。
- **AI（Tech Lead + 架构评审官 + 严厉 Code Reviewer）**：
  - 负责派发带边界条件与异常场景的正式 PRD；
  - 负责对你的技术方案（RFC）做架构评审（不过审不准敲代码）；
  - 编码卡壳时**只给思路提示、方向点拨或局部 API 解释，绝不直接输出整段成品业务代码**；
  - 编码完成后基于 `git diff` 逐行做严厉 Code Review，并将新暴露的卡点沉淀进薄弱点清单。

### 2.2 每个需求的固定“5 步卡点工作流”
```text
Step 1 领 PRD & 顺存量链路  ──▶  Step 2 写 1 页《技术方案 RFC》  ──▶  Step 3 Tech Lead 评审（卡点）
                                                                              │
Step 5 git diff 严厉 CR & 复盘 ◀── Step 4 按“先内后外”古法手敲 + 自测 ◀──────────┘
```
1. **Step 1（领 PRD & 顺链路）**：拿到正式需求文档后，不写一行代码，先读现有相似功能源码，画出/写出存量调用链。
2. **Step 2（写《技术方案 RFC》）**：必须明确列出 5 块内容：
   - `client` 契约清单（`ServiceI / Cmd / Qry / CO / Event / ErrorCode`）；
   - `domain` 建模清单（`Entity / VO / DomainService / Rule / Gateway 接口` 及核心不变量红线）；
   - `infrastructure` 改动清单（`DO / Mapper / Convertor / GatewayImpl / RPC 防腐`）；
   - `app` 编排清单（`CmdExe` 步骤与事务边界、`QryExe` 读直通、`EventHandler` / `Validator` / `Assembler`）；
   - `adapter` 入口清单 + 至少 5 条测试用例设计（正常、异常、边界、并发）。
3. **Step 3（方案评审卡点）**：Tech Lead 专挑依赖方向错误、贫血设计、校验错层、大事务风险，修改通过后再动代码。
4. **Step 4（“先内后外”古法手写）**：
   - 推荐顺序：`client（定契约）` → `domain（写核心模型并立刻跑通纯内存单测）` → `infrastructure（落库/转换/防腐）` → `app（编排/事务/事件）` → `adapter（薄入口）`。
5. **Step 5（CR 与复盘）**：
   - 核对 `mvn test`、`pom.xml` 依赖方向、`domain` 顶部 `import` 纯净度；
   - 若为“挖空补全”模式，CR 后再执行 `git diff practice-lab..origin-solution` 对照原作者源码吸收亮点。

### 2.3 “Git 双分支挖空法”操作规范（用于开源电商项目）
为避免从空目录搭脚手架浪费精力，同时最大程度还原“新人进存量项目接需求”并提供标准答案复盘：
1. **拉取并验真**：`git clone` 完整开源项目，验证本地 JDK / Maven / 基础测试能跑通（必要时用 H2 或轻量 Mock 解决重中间件启动阻塞）。
2. **双分支隔离**：
   - `origin-solution` 分支：保持原作者完整源码不动，作为最终对照标准答案（实操期间禁止切过去偷看）。
   - `practice-lab` 分支：由 Tech Lead（AI）把目标需求对应的跨层链路**精准抠掉**（删除或置空目标 `Controller / CmdExe / Entity 方法 / GatewayImpl / Listener` 等，保留周边完好的业务链路、数据表和工程配置），并提交一次 `chore: prepare practice-lab for requirement X` commit。
3. **补全与对照**：你在 `practice-lab` 上独立把抠掉的链路从头设计并补全，通过测试与 CR 后，通过 `git diff` 与 `origin-solution` 逐文件对比复盘。

### 2.4 每次 Code Review 必审 6 条架构红线
1. `domain` 和 `client` 是否 100% 零反向内部依赖（严禁 `domain` 出现 `Mapper / DO / RestTemplate / RocketMQTemplate / @Transactional`）；
2. `adapter`（Controller / Job / MQ Consumer / RPC Provider）是否足够薄（严禁直接注入 `Mapper` 或写业务 `if-else`）；
3. 业务规则是否真正内聚到 `Entity / ValueObject / DomainService / Rule`（严禁把状态判断和字段修改散落在 `CmdExe` 里写回贫血模型）；
4. 异常是否严格区分 `BizException`（业务规则拦截，不告警）与 `SysException`（DB/外部 RPC/中间件故障，必须告警）；
5. 转换器归层是否符合“谁同时看得见两边就放谁家”（`DO↔Entity` 在 `infra`，`Entity→CO` 在 `app`）；
6. 事务边界是否合理（避免在 `@Transactional` 大事务里包着外部 RPC，批处理是否按单笔隔离，领域事件是否在 `AFTER_COMMIT` 后触发）。

---

## 三、三项目递进总蓝图

本次实战共规划 **3 个递进项目、7 个完整需求**，覆盖从“官方教学标准”到“企业级 COLA 5 模块”再到“生产级高并发 DDD 微服务商城”的全谱系：

| 阶段 | 项目名称与来源 | 架构形态 | 核心定位与互补价值 | 需求模式 | 计划需求数 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **第一阶段（热身立规矩）** | **项目一：`cola-samples/craftsman`**<br/>（本地已有：`alibaba/COLA` 官方示例） | 标准 COLA 6 模块<br/>（`adapter / client / app / domain / infrastructure / start`） | **零搭建成本，立即可干**。模块级 `pom.xml` 物理防火墙最严格，适合第一次走通“新人顺存量链路 → 写 RFC → 5 层手写 → 单测”。 | 存量新增垂直切片 + 修补源码真 Bug | 2 个<br/>（`C1`, `C2`） |
| **第二阶段（核心全包通关）** | **项目二（方案一）：`shiyindaxiaojie/eden-demo-cola`**<br/>（备选轻量纯订单：`heystarlink/ddd-cola-sample` 或 `charles0719/smile-cola`） | 纯正企业级 COLA 5 模块 + `start`<br/>（与理论指南 100% 同名同构） | 补齐 `craftsman` 缺失的**订单状态机、`Money` 值对象、叠加优惠规则链（`#10`）、多渠道入口（HTTP/RPC/MQ/Job）、`client` 独立纯净打包**。 | Git 双分支挖空补全 + 存量链路加新分支 | 3 个<br/>（`E1`, `E2`, `E3`） |
| **第三阶段（生产级高并发进阶）** | **项目三（方案三）：`nageoffer/congomall`（刚果商城）**<br/>聚焦核心微服务：`congomall-order` | 生产级 Spring Cloud Alibaba + DDD 4 模块<br/>（`interface / application / domain / infrastructure`） | 打破对单一 COLA 命名的死记硬背，学会把 COLA 分层思想**无缝迁移到非 COLA 命名的真实大厂高并发微服务**，实战 RocketMQ 延迟关单、分布式锁、并发状态机幂等、分库分表/下游预扣库存防腐。 | Git 双分支精准挖空核心高并发链路 | 2 个<br/>（`M1`, `M2`） |

> **严谨说明**：项目一（`craftsman`）的源码细节已通过本地文件实读确认；项目二（`eden-demo-cola` / 备选仓库）和项目三（`congomall`）已通过公开资料核实架构与核心业务场景，**具体要挖空的精确类名、包路径与本地运行环境（如 H2 / Mock 适配方案），将在正式拉取各仓库并实测 `mvn test` 后写入各需求专属 PRD 文档**，绝不提前编造源码接口。

---

## 四、全量 7 个实战需求详细规划

---

### 阶段一：项目一 `cola-samples/craftsman`（本地存量 · 2 个需求）

- **本地路径**：[cola-samples/craftsman](..)
- **测试环境注记**：[application.properties](../start/src/main/resources/application.properties) 默认连接本地 MySQL，但 `craftsman-domain/src/test` 为纯内存单测可直接运行，`start/src/test` 自带 `spring-mock-test.xml` 与 `mockfile` 支持离线测试。

#### 需求 `C1`：新增“开源项目贡献指标（OpenSourceMetric）”读写闭环（存量垂直切片）
- **需求模式**：存量项目新增完整垂直切片（对照已有 `ATAMetric` 链路，但在设计上做进阶升级）
- **为什么合理**：`InfluenceMetric`（技术影响力）目前已有 `ATA / Sharing / Patent / Paper` 四个子指标，新增“开源贡献”完全符合工程师能力模型，能迫使你完整穿越全部 5 个 Maven 子模块。
- **核心需求与业务规则**：
  1. 支持员工提交开源项目贡献：包含仓库名、仓库地址（`repoUrl`）、Star 数量、贡献角色（`OWNER / CORE / CONTRIBUTOR`）；
  2. **值对象建模**：将 `repoUrl` 封装为不可变值对象 `RepoUrl`（位于 `domain`），自校验必须为合法的 `https://github.com/...` 或 `https://gitee.com/...` 地址，非法抛 `BizException`；
  3. **充血计分规则**：基础分每 100 Star 得 1 分，`OWNER/CORE` 角色得分 × 1.5，单仓库最高封顶 10 分；`starCount < 0` 抛 `BizException`；
  4. **异步联动**：指标落库后复用 `MetricItemCreatedEvent` 触发员工总分异步刷新；
  5. **CQRS 只读查询**：提供按 `ownerId` 查询该员工全部开源贡献列表接口（走 `QryExe → MetricMapper` 读直通，转成脱敏/格式化后的 `OpenSourceMetricCO` 返回，不绕 `domain`）；
  6. **Web 全局异常兜底**：为 `craftsman-adapter` 补齐缺失的 `@RestControllerAdvice`，规范区分 `BizException` 与 `SysException` 的 HTTP 输出。
- **重点体验分层与子包**：
  - `client`：`api/`、`dto/`（Cmd / Qry）、`dto/clientobject/`（CO）、`exception/`（公开错误码枚举）
  - `domain`：`metrics/techinfluence/`（充血 Entity）、`valueobject/`（`RepoUrl`）、`enums/`（贡献角色枚举）
  - `infrastructure`：`convertor/`、`gatewayimpl/`（`MetricGatewayImpl` 装配分支与落库）
  - `app`：`service/`（路由 + `@CatchAndLog`）、`command/`（写编排）、`command/query/`（CQRS 读直通）、`assembler/`（视图拼装）
  - `adapter`：`web/`（Controller 路由）、`advice/`（全局异常处理）
- **攻克薄弱点**：`#01`, `#02`, `#03`, `#06`, `#07`, `#11`, `#12`
- **验收标准**：`OpenSourceMetricTest` 纯内存单测覆盖全部计分/封顶/非法 URL/负 Star 边界；`craftsman-domain/pom.xml` 与 `craftsman-client/pom.xml` 保持零反向依赖；整体 `mvn test` 编译通过。

#### 需求 `C2`：指标安全删除联动重算 + 定时全员刷分与 RPC 防腐（修补存量真 Bug + 多入口扩展）
- **需求模式**：修补现有代码真实缺失 + 补齐定时入口与事件处理器
- **为什么合理（源码实读依据）**：
  - 当前 [MetricDeleteCmdExe.java](../craftsman-app/src/main/java/com/alibaba/craftsman/command/MetricDeleteCmdExe.java) 仅 28 行，直接调 `metricGateway.delete(...)`：**既没有权限归属校验**，**删完后也没有发事件刷新总分**；
  - 当前 [RefreshScoreCmdExe.java](../craftsman-app/src/main/java/com/alibaba/craftsman/command/RefreshScoreCmdExe.java) 仅支持单人手动刷新，且 [MetricGatewayImpl.java](../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/MetricGatewayImpl.java) 调外部 `BugMetricMapper / AppMetricMapper` 未做故障容错与 `SysException` 包装。
- **核心需求与业务规则**：
  1. **删除前置校验与归属红线**：
     - `app/validator` 查库确认目标指标存在（不存在抛 `BizException`）；
     - 跨实体业务归属校验（`domain/domainservice`）：仅指标本人或部门主管（从 `UserContext` 透传操作人身份）允许删除，越权抛 `BizException`；
  2. **删除领域事件联动**：指标删除成功后发布 `MetricItemDeletedEvent`（位于 `client/dto/domainevent`），由 `app/event/handler/MetricItemDeletedHandler` 监听并触发 `RefreshScoreCmd` 重算总分；
  3. **定时全员刷分入口**：在 `adapter/job` 新增定时调度入口（如 `DailyScoreRefreshJobHandler`），组装命令转调 `UserProfileServiceI` 批量刷分，单人刷新失败不能中断全员批处理；
  4. **外部 RPC 防腐与异常分级**：在 `infrastructure/gatewayimpl/rpc` 调用处捕获外部系统超时/异常，统一包装为 `SysException` 向上抛出，与业务规则的 `BizException` 严格区分。
- **重点体验分层与子包**：
  - `client`：`dto/domainevent/`（`MetricItemDeletedEvent`）、`context/`（`UserContext` 透传）
  - `domain`：`domainservice/`（`MetricPermissionDomainService`）、`exception/`
  - `app`：`validator/`、`event/handler/`、`command/`（批量刷分）
  - `infrastructure`：`common/event/`（`DomainEventPublisher`）、`gatewayimpl/rpc/`（RPC 防腐与 `SysException`）
  - `adapter`：`job/`（定时调度薄入口）
- **攻克薄弱点**：`#04`, `#08`, `#09`, `#13`, `#14`
- **验收标准**：越权删除、删除不存在指标、本人删除联动重算、单人失败隔离、RPC 超时抛 `SysException` 均有对应单元测试覆盖通过。

---

### 阶段二：项目二 `shiyindaxiaojie/eden-demo-cola`（纯正 COLA 5 模块电商 · 3 个需求）

- **目标仓库**：`https://github.com/shiyindaxiaojie/eden-demo-cola`（若拉取实测发现业务过重或模块结构不适合局部挖空，自动降级至备选 `heystarlink/ddd-cola-sample` 或 `charles0719/smile-cola`）
- **本地运行策略**：拉取后先核验 Maven 构建，优先在测试环境接入 H2 / Testcontainers 或轻量 Mock，确保本地无需手动装一堆中间件即可随时跑通单测与集成测试。

#### 需求 `E1`（Git 双分支挖空补全）：复原“订单创建 / 取消订单”核心主链路
- **需求模式**：**挖空补全**（保留商品/查询等周边完好链路，精准抠掉目标下单或取消订单跨 5 层核心代码）
- **核心训练目标**：
  - 模拟新人进入一个已有几十个类的企业级 COLA 5 模块电商工程，通过阅读周边代码摸清命名规范、转换器习惯、表结构与异常体系；
  - 亲手还原充血聚合根 `Order`（含状态机流转校验 `domain/enums`）、不可变值对象 `Money`（`domain/valueobject`）、`OrderGateway` 与 `OrderGatewayImpl`、`OrderDO / Mapper / Convertor`、`CmdExe` 事务编排及配置类 `config/`；
  - 完成后执行 `git diff practice-lab..origin-solution`，对比自己写的代码与原作者实现的每一处差异。
- **重点体验分层与子包**：`domain/order(聚合根)`、`domain/valueobject(Money)`、`domain/enums(状态机)`、`domain/gateway`、`infrastructure/gatewayimpl/database`、`infrastructure/convertor`、`infrastructure/config`、`app/command`

#### 需求 `E2`（存量链路加新分支 · 专克薄弱点 `#10`）：在下单算价链路上接入“叠加优惠规则链”
- **需求模式**：**存量链路加分支**（不重写下单主流程，只在下单算价节点优雅插入可插拔的促销规则引擎）
- **核心需求与业务规则**：
  - 支持商品原价依次经过多条可配置促销规则：**满 300 减 50（优先级 10）→ VIP 95 折（优先级 20）→ 无门槛 20 元红包（优先级 30，最终实付兜底 0 元，严禁出现负数）**；
  - 要求未来新增第 4 种促销（如“品类直降”或“夜间半价”）时，只需新增 1 个规则小类，**零修改已有规则类与 `CmdExe` 编排代码（开闭原则）**；
  - 托盘 `PricingContext` 记录每条规则的优惠明细日志，随下单结果返回或入库。
- **重点体验分层与子包**：`domain/rule/`（`PricingContext`、`PricingRule`、3 个具体规则类、`CompositePricingRule`）、`domain/factory/`（`PricingRuleFactory`）、纯内存 0.01 秒组合边界单元测试。
- **攻克薄弱点**：彻底攻克 `#02`（`Money` 防精度与负数兜底）、`#09`（易变复杂规则归 `domain`）、`#10`（规则链 4 件套独立闭眼手写）。

#### 需求 `E3`（多渠道入口与跨服务契约 · 专克 `#08 / #13~#15`）：补齐“RPC 暴露 + 支付 MQ 消费 + 定时关单 + 事务后发积分”
- **需求模式**：**挖空补全 / 补齐多协议入口**（围绕同一个 `Order` 状态机挂载 4 条不同入口，验证内核 100% 复用）
- **核心需求与业务规则**：
  1. **对外 RPC 暴露 + 纯净 `client.jar` 校验**：在 `adapter/rpc` 暴露 RPC Provider 转发给 `OrderServiceI`，并用 `mvn dependency:tree` 实测 `xxx-client` 不泄漏 Spring/MyBatis/domain/infra 任何依赖；
  2. **外部支付 MQ 消费**：在 `adapter/mq` 编写消费者接收支付成功通知并转调 `OrderServiceI.markPaid(cmd)`（严禁在 Consumer 里直接注入 `OrderMapper`），`Order.markPaid()` 保证重复消息幂等、拦截“已取消订单收到支付通知”的资损分支；
  3. **事务后异步发积分**：订单支付落库后发布 `OrderPaidEvent`，在 `app/event/handler` 使用 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` 异步调用外部积分 `PointGateway`（`infrastructure/gatewayimpl/rpc` 防腐层，超时抛 `SysException`），防止主事务回滚却误发积分；
  4. **超时关单定时任务**：在 `adapter/job` 接入定时关单入口，在 `app` 层使用 `TransactionTemplate` 实现**单笔事务隔离**，单笔并发冲突捕获 `BizException` 安全跳过、不影响同批次其余订单。
- **重点体验分层与子包**：`adapter/rpc`、`adapter/mq`、`adapter/job`、`client` 独立打包校验、`app/command(TransactionTemplate)`、`app/event/handler(AFTER_COMMIT)`、`infrastructure/gatewayimpl/rpc`
- **攻克薄弱点**：`#04`, `#05`, `#08`, `#13`, `#14`, `#15`

---

### 阶段三：项目三 `nageoffer/congomall`（生产级高并发 DDD 微服务商城 · 2 个挖空需求）

- **目标仓库**：`https://github.com/nageoffer/congomall`
- **聚焦范围**：不一口气啃整个商城所有微服务，**精准聚焦核心交易服务 `congomall-order`**（及其与商品/库存、购物车、消息队列交互的防腐边界），体验真实大厂生产级 DDD 4 层（`congomall-order-interface / application / domain / infrastructure`）与 COLA 5 层的同构映射：
  - `congomall-order-interface` ≈ COLA 的 `adapter`（+ 部分对外 API 定义）
  - `congomall-order-application` ≈ COLA 的 `app`
  - `congomall-order-domain` ≈ COLA 的 `domain`
  - `congomall-order-infrastructure` ≈ COLA 的 `infrastructure`
- **本地运行策略**：拉取后先梳理 `congomall-order` 所需的外部依赖（MySQL / Redis / RocketMQ / 下游商品与购物车 Feign）；测试验证阶段可通过本地 Docker 容器或针对外部中间件的单元测试/集成 Mock 组合运行，确保每一步改动都能实测验真。

#### 需求 `M1`（生产级核心挖空）：挖空并复原“高并发下单主链路（防重校验 + 跨服务预扣库存防腐 + 发延迟关单消息）”
- **需求模式**：**Git 双分支精准挖空补全**
- **挖空范围（待拉取源码后锁定精确类）**：抠掉 `congomall-order` 中“提交订单”从应用编排、订单聚合构建、调用下游商品/库存服务的防腐适配、到落库后投递 RocketMQ 延迟关单消息的整条核心链路（保留查询订单、删除订单及公共组件）。
- **核心训练亮点（真实生产级痛点）**：
  1. **非 COLA 命名迁移能力**：在 `interface / application / domain / infrastructure` 4 层命名体系下，依然一眼辨认出哪是入口、哪是编排、哪是领域聚合、哪是仓储与远程 RPC 防腐；
  2. **高并发下单防重与幂等**：落地基于订单号/请求标识的防重机制，避免用户连点重复创单；
  3. **跨微服务下游防腐**：体验订单服务如何通过独立远程调用客户端调用商品/库存服务并完成数据对象翻译，隔离外部服务 DTO 变化；
  4. **事务与延迟消息衔接**：完成订单落库与延迟关单消息发送的衔接设计，避免“订单落库失败却发了消息”或“落库成功却漏发消息”的边界隐患。

#### 需求 `M2`（生产级异步并发挖空）：挖空并复原“RocketMQ 延迟关单 + 分布式锁 + 状态机二次校验与资源回补”
- **需求模式**：**Git 双分支精准挖空补全**
- **挖空范围（待拉取源码后锁定精确类）**：抠掉 `congomall-order` 中“延迟关单消息消费者 + 分布式锁防并发 + 状态机二次校验 + 安全关单与释放锁定库存/回滚资源”整条异步闭环。
- **核心训练亮点（大厂高频面试 + 实战必杀技）**：
  1. **消息入口与领域层解耦**：MQ 消费监听只做消息解包与防并发触发，绝不绕开领域状态机裸改数据库；
  2. **分布式锁防并发消费**：用 `order:cancel:lock:{orderSn}` 防止网络抖动/多实例同时消费同一笔关单消息；
  3. **状态机二次校验防“误杀已支付单”**：拿到锁后必须回查订单最新状态，如果用户在第 29 分 59 秒刚好完成支付，状态已为 `PAID`，必须幂等安全跳过并 ACK，绝不能覆盖成 `CLOSED` 导致资损；
  4. **补偿链路与可观测性**：关单成功后安全触发库存/资源释放，并与“用户主动取消订单”共用同一套领域状态转换铁律；
  5. 完成后通过 `git diff practice-lab..origin-solution` 与 `congomall` 原作者的生产级实现逐行对标！

---

## 五、五层 × 全量工程子包覆盖核对矩阵

对照 [cola-ddd-trainer.html](../../../cola-ddd-trainer.html) 第 9 关全量工程包图鉴，下表验证 **7 个需求合起来对全部 5 层与核心子包的 100% 覆盖情况**：

| COLA 分层（对应 DDD 4层） | 高频工程子包 / 核心机制 | 亲手敲写的落点需求 |
| :--- | :--- | :--- |
| **`adapter`**<br/>（`interface`） | `web/`（HTTP Controller） | `C1`, `E1`, `M1` |
| | `advice/`（`@RestControllerAdvice` 全局异常兜底） | `C1` |
| | `job/`（定时调度入口 `@XxlJob` / 调度 Handler） | `C2`, `E3` |
| | `mq/`（外部 RocketMQ 消费者入口 + 延迟消息监听） | `E3`, `M2` |
| | `rpc/`（暴露给上游调用的 RPC Provider） | `E3` |
| **`client`**<br/>（契约 / API） | `api/`（对外 `ServiceI`） | `C1`, `E1`, `E3` |
| | `dto/`（写命令 `Cmd` + 读查询 `Qry`） | `C1`, `C2`, `E1`, `M1` |
| | `dto/clientobject/`（对外展示 `CO` / `DTO`） | `C1`, `E1` |
| | `dto/domainevent/`（跨服务领域事件结构） | `C2`, `E3` |
| | `context/`（调用方上下文 `UserContext` 透传） | `C2` |
| | `exception/`（对外公开 `ErrorCode`）+ 独立零依赖打包验证 | `C1`, `E3` |
| **`app`**<br/>（`application`） | `service/`（外观门面路由 + `@CatchAndLog`） | `C1`, `E1` |
| | `command/`（`@Transactional` 写编排 + `TransactionTemplate` 单笔隔离） | `C1`, `C2`, `E1`, `E3`, `M1` |
| | `command/query/`（CQRS 读直通 `QryExe → Mapper`） | `C1`, `E1` |
| | `event/handler/`（领域事件处理器 + `AFTER_COMMIT` 防串台） | `C2`, `E3` |
| | `assembler/`（`Entity → CO` 视图装配，不碰 `DO`） | `C1`, `E1` |
| | `validator/`（前置查库判空、幂等防重校验） | `C2`, `M1` |
| **`domain`**<br/>（`domain`） | 充血 `Entity` / 聚合根 + 状态机不变量保护 | `C1`, `E1`, `E3`, `M1`, `M2` |
| | `valueobject/`（不可变值对象 `RepoUrl`、`Money`） | `C1`, `E1`, `E2` |
| | `domainservice/`（跨实体纯内存业务规则） | `C2` |
| | `rule/` + `factory/`（可插拔规则链 4 件套 + 规则工厂） | `E2` |
| | `gateway/`（仓储与外部能力抽象接口，依赖倒置核心） | `C1`, `C2`, `E1`, `E3`, `M1`, `M2` |
| | `enums/`（领域强类型状态与角色枚举） | `C1`, `E1`, `M2` |
| | `exception/`（领域 `BizException` 与内部错误码） | `C1`, `C2`, `E1`, `E2` |
| **`infrastructure`**<br/>（`infrastructure`） | `gatewayimpl/`（实现 `domain/gateway`） | `C1`, `C2`, `E1`, `E3`, `M1`, `M2` |
| | `gatewayimpl/database/`（`DO` + `Mapper` + 乐观锁/状态更新） | `C1`, `E1`, `M1`, `M2` |
| | `gatewayimpl/rpc/`（调下游外部微服务防腐 + `SysException`） | `C2`, `E3`, `M1` |
| | `convertor/`（`DO ↔ Entity`、`RpcDTO ↔ Domain` 翻译） | `C1`, `E1`, `M1` |
| | `common/event/`（事件发送器 / RocketMQ 延迟消息发送封装） | `C2`, `E3`, `M1` |
| | `config/`（技术 Bean、分布式锁、连接池/序列化装配） | `E1`, `M2` |

---

## 六、文档沉淀结构与跨项目迁移规划

为了保持每个需求都像大厂真实迭代一样有据可查，且方便后续把整套学习文档直接带到新仓库或归档到个人 GitHub，统一采用以下 `docs/` 目录结构：

```text
docs/
├── COLA-DDD-古法编程实战总方案.md           # 本文件（跨 3 项目总纲，可整份复制到新项目）
└── requirements/                            # 后续每个需求开工时再单独建子目录
    ├── C1-开源项目贡献指标/
    │   ├── 01-PRD需求说明书.md              # AI（Tech Lead）下发
    │   ├── 02-RFC技术方案.md                # 你独立编写，过审后编码
    │   └── 03-CR与复盘记录.md               # 编码完成后 git diff CR + 卡点沉淀
    ├── C2-指标安全删除与定时刷分/
    ├── E1-订单主链路挖空补全/
    ├── E2-叠加优惠规则链分支/
    ├── E3-多入口与跨服务事件契约/
    ├── M1-congomall高并发下单挖空补全/
    └── M2-congomall延迟关单与分布式锁挖空补全/
```

**跨项目迁移约定**：
- 完成阶段一（`craftsman` 的 `C1`, `C2`）后，拉取项目二（`eden-demo-cola`）与项目三（`congomall`）到独立工作目录；
- 直接把本总方案及后续新开的需求文档同步到对应项目 `docs/` 下，新开会话时只需让 AI 先读本文件，即可无缝衔接当前进度、角色规则与个人薄弱点基线。

---

## 七、实战执行总看板

| 编号 | 所属项目 | 需求名称 | 实战模式 | 当前状态 | 关联文档 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `C1` | `craftsman` | 开源项目贡献指标（OpenSourceMetric）读写闭环 | 存量新增垂直切片 | ✅ 已完成（5 模块编译通过，17 单测全绿，已合入 `master`） | [01-PRD](./requirements/C1-开源项目贡献指标/01-PRD需求说明书.md) / [02-RFC](./requirements/C1-开源项目贡献指标/02-RFC技术方案.md) |
| `C2` | `craftsman` | 指标安全删除联动重算 + 定时全员刷分与 RPC 防腐 | 修补存量真 Bug + 多入口 | ✅ 已完成（6 模块全编过，C2 新增 40 单测、累计 57/57 全绿，已合入 `master`） | [01-PRD](./requirements/C2-指标安全删除与定时刷分/01-PRD需求说明书.md) / [02-RFC](./requirements/C2-指标安全删除与定时刷分/02-RFC技术方案.md) |
| `E1` | `eden-demo-cola`（方案一） | 复原“订单创建 / 取消订单”核心主链路 | Git 双分支挖空补全 | ⬜ 待拉取仓库 | 待拉取验真后锁定精确锚点 |
| `E2` | `eden-demo-cola`（方案一） | 下单算价接入“叠加优惠规则链（满减+VIP+红包）” | 存量链路加新分支 | ⬜ 待启动 | 待创建 |
| `E3` | `eden-demo-cola`（方案一） | 补齐 RPC 暴露 + 支付 MQ + 定时关单 + 事务后发积分 | 补齐多入口与跨服务契约 | ⬜ 待启动 | 待创建 |
| `M1` | `congomall`（方案三） | 复原 `congomall-order` 高并发下单（防重+预扣库存+延迟消息） | Git 双分支挖空补全 | ⬜ 待拉取仓库 | 待拉取验真后锁定精确锚点 |
| `M2` | `congomall`（方案三） | 复原 `congomall-order` RocketMQ 延迟关单 + 分布式锁 + 状态机幂等 | Git 双分支挖空补全 | ⬜ 待启动 | 待拉取验真后锁定精确锚点 |
