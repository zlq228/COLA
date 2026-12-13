# 需求 C2 · RFC 技术方案（人机共建 · 思路你定、文档我写）

- **关联 PRD**：[01-PRD需求说明书.md](./01-PRD需求说明书.md)
- **协作方式**：你带着思考来捋链路、提方案、做拍板；AI 负责核验真实源码、纠偏排雷，并由 AI 代笔把定稿沉淀进本文档
- **方案状态**：
  - ✅ **第 1 块（指标安全删除链路）**：已完成（CR 通过，跨 4 层 20 个新单测 + C1 17 个回归单测 37/37 全绿）
  - ✅ **第 2 块（删除领域事件联动刷总分）**：已完成（CR 通过，全量 39/39 单测绿灯，已独立提交推送）
  - ✅ **第 3 块（`adapter/job` 定时全员刷分 + 游标分批 + 有界线程池）**：已完成（CR 通过，新增 3 个跨层测试类 11 个用例，全量 50/50 单测绿灯，6 模块编译通过）
  - ✅ **第 4 块（`infra/rpc` 外部 RPC 异常防腐）**：已完成（三段式 ACL CR 通过，新增 `MetricRpcAntiCorruptionTest` 7/7，全量 12 个测试类 57/57 绿灯，6 模块全编过）

---

## 一、存量源码调研事实（AI 已实读核验）

1. **`MetricMapper` 已经自带 `getById` 查询**：
   - [MetricMapper.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/database/MetricMapper.java) 与 [MetricMapper.xml](../../../craftsman-infrastructure/src/main/resources/mybatis/MetricMapper.xml) 已有 `MetricDO getById(@Param("id") String id)`（SQL 已带 `WHERE id = #{id} and IS_DELETED = 'n'`），无需新增 SQL。
2. **存量建表与组织关系字段核实**：
   - 详见 [TableCreationDDL.sql](../../../craftsman-infrastructure/src/main/resources/TableCreationDDL.sql)，系统仅有 `metric` 与 `user_profile` 两张表，**无独立汇报关系表或直属上级 ID 字段**。
   - 组织与主管信息直接存在 `user_profile` 表中：`dep`（部门）与 `is_manager`（是否主管，存量代码与测试约定取值为 `"y"` / `"n"`）。
   - 直接复用现成的 [UserProfileGateway.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/gateway/UserProfileGateway.java) 的 `getByUserId(userId)` 即可同时查出操作人和指标归属人的档案。
3. **存量事件发布与监听并未真正接通（第 2 块处理）**：
   - [DomainEventPublisher.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/common/event/DomainEventPublisher.java) 方法体为空；[MetricItemCreatedHandler.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/event/handler/MetricItemCreatedHandler.java) 未贴 `@Component` 与 `@EventListener`。
4. **存量 `UserProfileMapper` 现状（第 3 块处理）**：
   - 仅有 `listByDep(String dep)`，无查全员方法；且 [UserProfileMapper.xml](../../../craftsman-infrastructure/src/main/resources/mybatis/UserProfileMapper.xml) 第 84-100 行存在 `totalScore != 0` 跳过更新 0 分的老坑。
5. **`@CatchAndLog` 行为提醒（第 3 块处理）**：
   - [UserProfileServiceImpl.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/service/UserProfileServiceImpl.java) 贴了 `@CatchAndLog`，内部异常会被转为失败 `Response` 返回而不向外抛。

---

## 二、第 1 块定稿：指标安全删除链路（已拍板）

### 2.1 操作人传参决策（务实原则：不引入 `UserContext`）
- **决策结论**：**不新增 `UserContext` 包装，直接复用存量 [CommonCommand.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/dto/CommonCommand.java) 已有的 `operater` 字段**（`MetricDeleteCmd` 已继承 `CommonCommand`）。
- **原因**：当前仅需传递一个 `operatorId`，复用现成字段零冗余、零破坏性；未来真正需要透传姓名/租户/角色等扩展字段时再引入 `UserContext`。
- **HTTP 入口约定**：
  - 在 [MetricsController.java](../../../craftsman-adapter/src/main/java/com/alibaba/craftsman/web/MetricsController.java) 新增 `DELETE /metrics/{metricId}`；
  - 通过 `@RequestHeader(value = "X-Operator-Id", required = false) String operatorId` 接收网关/调用方透传的操作人 ID（`required = false` 确保缺失请求头时不抛框架 400，统一进入业务校验抛出 `BizException`）；
  - Controller 保持极薄：仅组装 `MetricDeleteCmd`（`setMetricId(metricId)`、`setOperater(operatorId)`）并转发给 `metricsService.deleteMetric(cmd)`。
- **安全边界**：绝不信任前端传入的部门或主管标记，仅信 `operatorId`，所有档案信息（`dep`、`isManager`）一律回库查询。

### 2.2 轻量指标快照值对象（`MetricRecord`）
- **为什么不返回 `MetricDO` 或 `MetricItem`**：
  - `craftsman-domain` 严禁依赖 `infrastructure` 的 `MetricDO`；
  - `MetricItem` 是抽象类且不含数据库 `id` 字段，删除场景也不需要将 8 种 `metric_item` JSON 反序列化为具体子类。
- **定稿设计**：
  - 在 `craftsman-domain` 的 `valueobject` 包下新建不可变/轻量值对象 `MetricRecord`，包含 7 个字段：`id`、`userId`（指标归属人）、`mainMetric`、`subMetric`、`metricItemJson`（原样透传 JSON 文本，不做反序列化）、`creator`、`modifier`；
  - 在 [MetricGateway.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/gateway/MetricGateway.java) 新增：`MetricRecord getById(String id);`；
  - 在 [MetricConvertor.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/convertor/MetricConvertor.java) 新增：`toMetricRecord(MetricDO metricDO)`（`metricDO == null` 时返回 `null`）；
  - 在 [MetricGatewayImpl.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/MetricGatewayImpl.java) 实现 `getById(id)`：调用 `metricMapper.getById(id)` 并通过 `MetricConvertor.toMetricRecord(...)` 返回。

### 2.3 校验严格拆层（`app/validator` vs `domain/domainservice`）

#### ① 前置查库判空与上下文装载：`app/validator/MetricDeleteValidator`
- **职责**：负责所有需要 I/O 查库的存在性校验，并顺手把查出来的对象装入轻量内存上下文（如 `MetricDeleteContext`，含 `metricRecord`、`operator`、`metricOwner`、`operatorId`）返回给 `MetricDeleteCmdExe`，避免重复查库。
- **校验步骤**：
  1. 校验 `cmd`、`cmd.getMetricId()`、`cmd.getOperater()` 均非空（`trim().isEmpty()` 也视为无效），否则抛 `BizException`；
  2. 调 `metricGateway.getById(metricId)`，为 `null`（不存在或已逻辑删除）抛 `BizException("指标不存在或已被删除")`；
  3. 调 `userProfileGateway.getByUserId(operatorId)` 确认操作人档案存在，为 `null` 抛 `BizException("操作人档案不存在")`；
  4. **查库优化**：若 `operatorId.equals(metricRecord.getUserId())`（本人删自己），直接复用操作人 `UserProfile` 作为 `metricOwner`；否则再调 `userProfileGateway.getByUserId(metricRecord.getUserId())` 查询指标归属人档案，为 `null` 抛 `BizException("指标归属人档案不存在")`。

#### ② 跨实体业务归属判定：`domain/domainservice/MetricPermissionDomainService`
- **职责**：100% 纯内存、零 DB/Gateway 依赖，专门判定“操作人是否有权删除指标归属人的指标”。
- **组件装配说明**：`craftsman-domain` 保持 100% 纯 Java、零 Spring 依赖（`cola-component-domain-starter` 中 Spring 为 `provided` 作用域，不向下传递），因此 `MetricPermissionDomainService` **不贴 `@Component`**，由无状态纯内存类直接实例化使用（如在 `MetricDeleteCmdExe` 中 `private final MetricPermissionDomainService ... = new ...()`，或通过 `config` 注册 `@Bean`），既保纯净又方便 0.01 秒纯内存单测。
- **核心方法**：`public void checkDeletePermission(UserProfile operator, UserProfile metricOwner)`
- **放行红线（仅以下两类人放行，其余一律抛 `BizException("无权删除他人指标")`）**：
  1. **指标本人**：`operator.getUserId() != null && operator.getUserId().equals(metricOwner.getUserId())`；
  2. **同部门主管**：`"y".equalsIgnoreCase(operator.getIsManager())` **且** 双方 `dep` 均非空且相等（`operator.getDep() != null && !operator.getDep().trim().isEmpty() && operator.getDep().equals(metricOwner.getDep())`）。

### 2.4 重构后的删除主流程骨架（`MetricDeleteCmdExe`）
```java
// 1. app/validator 查库校验并装载上下文（metricRecord、operator、metricOwner、operatorId）
MetricDeleteContext ctx = metricDeleteValidator.validateAndLoad(cmd);

// 2. domain/domainservice 纯内存校验归属权限（本人 或 同部门主管）
metricPermissionDomainService.checkDeletePermission(ctx.getOperator(), ctx.getMetricOwner());

// 3. infrastructure 网关执行逻辑删除
metricGateway.delete(ctx.getMetricRecord().getId(), ctx.getOperatorId());

// 4. [第 2 块补齐] 发布 MetricItemDeletedEvent 联动重算该员工总分
```

### 2.5 第 1 块五层文件改动清单（建议“先内后外”顺序编写）

| 编码顺序 | 模块层级 | 新增 / 修改文件（相对路径） | 核心职责 |
| :--- | :--- | :--- | :--- |
| 1 | `craftsman-domain` | 新增：`domain/valueobject/MetricRecord.java` | 7 字段轻量指标快照值对象（不可变） |
| 2 | `craftsman-domain` | 修改：`domain/gateway/MetricGateway.java` | 新增 `MetricRecord getById(String id)` |
| 3 | `craftsman-domain` | 新增：`domain/domainservice/MetricPermissionDomainService.java` | 纯内存校验“本人或同部门主管”删除权限 |
| 4 | `craftsman-infrastructure` | 修改：`convertor/MetricConvertor.java` | 新增 `toMetricRecord(MetricDO)` 转换方法 |
| 5 | `craftsman-infrastructure` | 修改：`gatewayimpl/MetricGatewayImpl.java` | 实现 `getById(String id)` |
| 6 | `craftsman-app` | 新增：`validator/MetricDeleteValidator.java`（含 `MetricDeleteContext`） | 前置判空 + 查库存在性校验 + 上下文装载 |
| 7 | `craftsman-app` | 修改：`command/MetricDeleteCmdExe.java` | 编排校验 → 领域服务判定 → 调用删除 |
| 8 | `craftsman-adapter` | 修改：`web/MetricsController.java` | 新增 `DELETE /metrics/{metricId}` 薄入口 |

> 注：`craftsman-client` 在第 1 块**无需修改任何文件**（直接复用现有 `MetricDeleteCmd` 与 `CommonCommand.operater`）。

### 2.6 第 1 块异常分级与单测验收要点

| 场景 | 异常类型 | 抛出层级 | 预期行为 |
| :--- | :--- | :--- | :--- |
| `metricId` 或 `operater` 为空 | `BizException` | `app/validator` | 拦截，不查库、不删除 |
| 指标不存在或已逻辑删除 | `BizException` | `app/validator` | 拦截，不删除 |
| 操作人或归属人档案不存在 | `BizException` | `app/validator` | 拦截，不删除 |
| 普通员工删他人指标 / 跨部门主管删指标 / 部门为空 | `BizException` | `domain/domainservice` | 拦截，不删除 |

- **`craftsman-domain` 纯内存单测（`MetricPermissionDomainServiceTest`）**：
  - 本人删自己指标 → 放行；
  - 同部门主管（`isManager = "y"` / `"Y"`）删下属指标 → 放行；
  - 同部门普通同事（`isManager = "n"` / `null`）删他人指标 → 抛 `BizException`；
  - 跨部门主管删他人指标 → 抛 `BizException`；
  - 部门为 `null` 或空串的主管删他人指标 → 抛 `BizException`。
- **`craftsman-app` 编排单测（`MetricDeleteCmdExeTest`，Mockito）**：
  - `metricId` / `operater` 为空 → 抛 `BizException`，不调用 `metricGateway.delete`；
  - 指标不存在 → 抛 `BizException`，不调用 `metricGateway.delete`；
  - 操作人越权 → 抛 `BizException`，不调用 `metricGateway.delete`；
  - 本人合法删除 → 只查 1 次 `userProfileGateway.getByUserId` 并成功调用 `metricGateway.delete`；
  - 同部门主管合法删除 → 查操作人与归属人档案并成功调用 `metricGateway.delete`。

---

## 三、第 2 块定稿：删除领域事件联动刷总分（已拍板）

### 3.1 整条事件闭环架构图
```text
MetricDeleteCmdExe (@Transactional)
   ├─ 1. validator 查库校验
   ├─ 2. domainService 校验删除权限
   ├─ 3. metricGateway.delete(...) 逻辑删除
   └─ 4. domainEventPublisher.publish(MetricItemDeletedEvent)
                 │
                 ▼ (Spring ApplicationEventPublisher)
      [主事务提交 AFTER_COMMIT 后触发；无事务时 fallbackExecution = true 兜底]
                 │
                 ▼ (按 Event Class 类型自动路由，绝不串台)
      MetricItemDeletedHandler (@Component + @TransactionalEventListener)
                 │
                 ▼ 组装 RefreshScoreCmd(event.getUserId())
      UserProfileServiceI.refreshScore(cmd)  ← 复用现成接口，零修改
```

### 3.2 已拍板的 4 个关键技术决策
1. **事件对象归层与字段（`craftsman-client`）**：
   - 在 `craftsman-client/.../dto/domainevent/` 下新建独立过去式事件类 `MetricItemDeletedEvent`（与 `MetricItemCreatedEvent` 严格分属不同 Class，天然防串台）；
   - 包含核心事实字段：`metricId`（被删除指标 ID）、`userId`（被删指标归属人 ID，用于重算谁的总分）、`mainMetricType`（主指标类型，与 `MetricItemCreatedEvent` 风格对齐）、`operator`（执行删除的操作人 ID）。
2. **接活事件广播站（`craftsman-infrastructure`）**：
   - 在 [DomainEventPublisher.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/common/event/DomainEventPublisher.java) 注入 Spring 的 `ApplicationEventPublisher`；
   - 在 `publish(Object domainEvent)` 中调用 `applicationEventPublisher.publishEvent(domainEvent)`（保留 `DomainEventPublisher` 这层门面抽象，未来切 RocketMQ/Kafka 时 `app` 层零改动）。
3. **事件发布位置与事务边界（`craftsman-app`）**：
   - 在 [MetricDeleteCmdExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/MetricDeleteCmdExe.java) 的 `execute(MetricDeleteCmd cmd)` 上加 `@Transactional(rollbackFor = Exception.class)`；
   - 在 `metricGateway.delete(...)` 成功执行后的下一行，组装 `MetricItemDeletedEvent` 并调用 `domainEventPublisher.publish(event)`（此时手里已有 `metricRecord` 和 `operator`，无需改动 `MetricGateway.delete` 签名）。
4. **事件监听处理器与顺手接活存量处理器（`craftsman-app`）**：
   - 新建 `craftsman-app/.../event/handler/MetricItemDeletedHandler.java`：
     - 类上贴 `@Component` + `@CatchAndLog`；
     - 方法 `execute(MetricItemDeletedEvent event)` 上贴 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`；
     - 逻辑：取出 `event.getUserId()` 组装 `RefreshScoreCmd`，调用 `userProfileService.refreshScore(cmd)`，返回 `Response.buildSuccess()`。
   - 顺手接活存量 [MetricItemCreatedHandler.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/event/handler/MetricItemCreatedHandler.java)：补上类注解 `@Component` 与方法注解 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)`，让新增指标的事件联动也真正运转起来。

> **依赖核验备注**：已实测 Maven 依赖树，`craftsman-app` 通过 `craftsman-infrastructure` 传递引入了 `org.springframework:spring-tx:5.3.23`，可直接使用 `@Transactional` 与 `@TransactionalEventListener`；`craftsman-domain` 依然保持零 Spring 依赖、本块零改动。

### 3.3 第 2 块文件改动清单（建议“先内后外”编码顺序）

| 编码顺序 | 模块层级 | 新增 / 修改文件（相对路径） | 核心职责 |
| :--- | :--- | :--- | :--- |
| 1 | `craftsman-client` | 新增：`dto/domainevent/MetricItemDeletedEvent.java` | 定义删除指标领域事件（`metricId / userId / mainMetricType / operator`） |
| 2 | `craftsman-infrastructure` | 修改：`common/event/DomainEventPublisher.java` | 注入 `ApplicationEventPublisher` 实现真正的事件发布 |
| 3 | `craftsman-app` | 修改：`command/MetricDeleteCmdExe.java` | 加 `@Transactional`，删库成功后发布 `MetricItemDeletedEvent` |
| 4 | `craftsman-app` | 新增：`event/handler/MetricItemDeletedHandler.java` | 监听 `MetricItemDeletedEvent`，组装 `RefreshScoreCmd` 调 `userProfileService.refreshScore` |
| 5 | `craftsman-app` | 修改：`event/handler/MetricItemCreatedHandler.java` | 顺手补上 `@Component` 与 `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)` |

### 3.4 第 2 块单测验收要点
- **发布端验证（`MetricDeleteCmdExeTest` 扩展）**：
  - 校验失败或越权删除抛 `BizException` 时：**既不调用 `metricGateway.delete`，也不发布 `MetricItemDeletedEvent`**；
  - 合法删除（本人或同部门主管）成功后：发布 `MetricItemDeletedEvent`，且事件中的 `metricId`、`userId`（归属人，注意主管删下属时必须刷**下属**的分而不是主管的分！）、`operator`（操作人）全部准确无误。
- **消费端与 Spring 路由验证（`MetricItemDeletedHandlerTest`）**：
  - 单独调用 `MetricItemDeletedHandler.execute(event)` → 正确组装 `RefreshScoreCmd(event.getUserId())` 并调用 `userProfileService.refreshScore(cmd)`；
  - Spring 上下文事件路由验证（使用轻量 `AnnotationConfigApplicationContext` 注册 `DomainEventPublisher` + `MetricItemDeletedHandler` + `MetricItemCreatedHandler`）：
    - 发布 `MetricItemDeletedEvent` → 仅触发 `MetricItemDeletedHandler`，**绝不串台触发 `MetricItemCreatedHandler`**；
    - 发布 `MetricItemCreatedEvent` → 仅触发 `MetricItemCreatedHandler`，**绝不串台触发 `MetricItemDeletedHandler`**。

---

## 四、第 3 块定稿：`adapter/job` 定时全员刷分 + 游标分批 + 有界线程池（已拍板）

### 4.1 整条高并发批处理架构图
```text
Spring @Scheduled 定时闹钟（每日凌晨 2:00，start/Application 开启 @EnableScheduling）
      │
      ▼
adapter/job/DailyScoreRefreshJobHandler（极薄入口：不碰 Mapper、不写循环）
      │ 组装 new RefreshAllScoreCmd() 并转发
      ▼
client/api/UserProfileServiceI.refreshAllScore(cmd)
      │
      ▼
app/service/UserProfileServiceImpl  →  app/command/RefreshAllScoreCmdExe（不加 @Transactional！）
                                              ├─ while (true) 主键游标分批（WHERE id > lastId LIMIT batchSize）
                                              ├─ 批内通过 infrastructure/config/scoreRefreshExecutor 并发刷分
                                              │    └─ CompletableFuture.supplyAsync: 单人 try-catch 隔离，返回 true/false
                                              ├─ CompletableFuture.allOf(...).join() 批末等待（防 OOM + 天然背压）
                                              ├─ 主线程无锁汇总 totalCount / successCount / failCount / failedUserIds
                                              └─ 返回 SingleResponse<RefreshAllScoreCO>（Job 侧发现 failCount > 0 打告警日志）
```

### 4.2 已拍板的 5 个核心技术决策
1. **主键游标分批防 OOM & 防深分页**：
   - 在 `UserProfileDO` 补充表已有主键 `private Long id;`；
   - 在 `craftsman-domain/.../valueobject/` 新增不可变轻量值对象 `UserIdCursor`（仅含 `Long id`、`String userId`）；
   - `UserProfileGateway` 新增 `List<UserIdCursor> listUserIdsAfterId(Long lastId, int batchSize)`，底层 SQL：
     `SELECT id, user_id FROM user_profile WHERE id > #{lastId} AND is_deleted = 'n' ORDER BY id ASC LIMIT #{batchSize}`；
   - 默认每批 `batchSize = 200`（`RefreshAllScoreCmd` 支持可选自定义，单测可传 `2` 验证多批翻页）。
2. **有界线程池技术基建（`craftsman-infrastructure/config/`）**：
   - 新建独立配置类 `ScoreRefreshThreadPoolConfig`（`@Configuration`，不污染空壳 `CraftsmanConfig`），注册 `@Bean("scoreRefreshExecutor")` 返回 `Executor`（底层 `ThreadPoolTaskExecutor`）：
     - `corePoolSize = 4`、`maxPoolSize = 8`、`queueCapacity = 200`（有界队列，严禁 `Executors.newFixedThreadPool`）；
     - `threadNamePrefix = "score-refresh-"`；
     - `rejectedExecutionHandler = new ThreadPoolExecutor.CallerRunsPolicy()`（队列满时由调用线程执行，天然背压不丢任务）；
     - 优雅停机：`waitForTasksToCompleteOnShutdown = true`、`awaitTerminationSeconds = 30`。
3. **批内并发 + 批末汇聚 + 单人失败隔离（不加外层 `@Transactional`）**：
   - `RefreshAllScoreCmdExe` 严禁加 `@Transactional`（避免全员大事务互相连累回滚与锁连接池）；
   - 每批拉取后，为批内每个 `userId` 提交一个 `CompletableFuture<Boolean>`：
     - 任务内部用 `try-catch(Exception e)` 包裹调用同层的 `refreshScoreCmdExe.execute(new RefreshScoreCmd(userId))`（避开 `UserProfileServiceImpl` 上 `@CatchAndLog` 吞异常）；
     - 若返回 `resp != null && resp.isSuccess()` 返回 `true`；否则或抛异常时打 `ERROR` 日志并返回 `false`（绝不向 `CompletableFuture` 抛未捕获异常导致整批中断）；
   - 调用 `CompletableFuture.allOf(...).join()` 等待本批全部完成，再由主线程单线程遍历结果累加统计与收集 `failedUserIds`（零线程安全问题），随后更新 `lastId` 拉下一批。
4. **失败不盲目重试 + 可观测返回体（`SingleResponse<RefreshAllScoreCO>`）**：
   - 每日刷分属于幂等离线全量汇总任务，不在批处理循环内无脑重试（避免 `BizException` 空转与下游故障雪崩）；
   - 通过 `RefreshAllScoreCO` 返回 `totalCount / successCount / failCount / failedUserIds`，Job 入口根据 `failCount > 0` 输出带失败名单的告警日志，供运维/开发排查后调用单人 `refreshScore` 补刷。
5. **顺手修复 `UserProfileMapper.xml` 0 分老 Bug**：
   - 去掉 [UserProfileMapper.xml](../../../craftsman-infrastructure/src/main/resources/mybatis/UserProfileMapper.xml#L84-L101) 中 `totalScore / appQualityScore / techInfluenceScore / techContributionScore / devQualityScore / checkinCodeQuantity` 的 `and xxx != 0` 条件，确保员工删光指标分数归 `0` 时能够正常落库更新。

### 4.3 第 3 块五层文件改动清单（分 4 小阶段手把手实现）

| 阶段 | 模块层级 | 新增 / 修改文件（相对路径） | 核心职责 |
| :--- | :--- | :--- | :--- |
| 阶段 1（契约与游标数据层） | `craftsman-client` | 新增：`dto/RefreshAllScoreCmd.java`、`dto/clientobject/RefreshAllScoreCO.java`；修改：`api/UserProfileServiceI.java` | 定义批量刷分命令、统计响应体与接口 |
| 阶段 1（契约与游标数据层） | `craftsman-domain` | 新增：`domain/valueobject/UserIdCursor.java`；修改：`domain/gateway/UserProfileGateway.java` | 定义游标快照值对象与游标查询网关接口 |
| 阶段 1（契约与游标数据层） | `craftsman-infrastructure` | 修改：`UserProfileDO.java`、`UserProfileMapper.java`、`UserProfileMapper.xml`、`UserProfileGatewayImpl.java` | 补 `id` 字段、实现主键游标分批 SQL、顺手修 0 分更新老坑 |
| 阶段 2（有界线程池配置） | `craftsman-infrastructure` | 新增：`config/ScoreRefreshThreadPoolConfig.java` | 注册有界线程池 Bean `scoreRefreshExecutor` |
| 阶段 3（并发批处理编排） | `craftsman-app` | 新增：`command/RefreshAllScoreCmdExe.java`；修改：`service/UserProfileServiceImpl.java` | 游标分批 + `CompletableFuture` 并发 + 单人异常隔离 + 主线程无锁汇总 |
| 阶段 4（定时调度薄入口） | `craftsman-adapter` & `start` | 新增：`job/DailyScoreRefreshJobHandler.java`；修改：`start/.../Application.java` | 定时任务薄入口 `@Scheduled` + 启动类 `@EnableScheduling` |

### 4.4 第 3 块单测验收要点
- **批量并发与游标翻页单测（`RefreshAllScoreCmdExeTest`）**：
  - 构造 5 个员工、`batchSize = 2`（验证精确分 3 批：2 + 2 + 1 翻页且无死循环）；
  - 模拟第 2 批中某员工抛 `SysException`（RPC 超时）、另一员工抛 `BizException`（档案异常），验证剩余员工全部刷分成功、批次不中断；
  - 断言 `totalCount = 5`、`successCount = 3`、`failCount = 2`、`failedUserIds` 精确命中失败的 2 个用户；
  - 验证使用真实多线程 `ThreadPoolTaskExecutor` 并发执行后统计数据准确无并发丢数；
  - 空库（0 个员工）安全返回全 0 统计且不报错。
- **线程池配置单测（`ScoreRefreshThreadPoolConfigTest`）**：
  - 验证 `scoreRefreshExecutor` 核心线程数、最大线程数、有界队列容量、线程名前缀及 `CallerRunsPolicy` 拒绝策略生效。
- **定时任务薄入口单测（`DailyScoreRefreshJobHandlerTest`）**：
  - 验证 `DailyScoreRefreshJobHandler.execute()` 正确转发调用 `UserProfileServiceI.refreshAllScore(...)` 且不直接碰数据库。

---

## 五、第 4 块定稿：`infra/rpc` 外部 RPC 异常防腐（大厂三段式 ACL 权威方案）

### 5.1 三段式防腐层架构图（全部位于 `craftsman-infrastructure`）
```text
MetricGatewayImpl（领域网关：专注组装领域模型 BugMetric / AppMetric）
        │
        ▼
BugMetricRpcClient / AppMetricRpcClient（独立 RPC 防腐层 ACL，位于 gatewayimpl/rpc/）
  ├─ 1. 异常防腐：捕获外部 RPC 全部异常 → 打带 userId + 下游标识的 ERROR 日志 → 统一包装抛出 SysException(errCode, msg, cause)
  ├─ 2. 防异常套娃：若捕获到已是 SysException 直接原样抛出，不二次包装
  └─ 3. 返回值防御：
        • BugMetric（单对象写算分）：返回 null → Fail-Fast 抛 SysException（绝不兜底 0 Bug 污染数据库总分）
        • AppMetric（集合接口）：返回 null → 打 WARN 日志并兜底为 Collections.emptyList()，且过滤列表中的 null 元素
        │
        ▼
BugMetricMapper / AppMetricMapper（视为外部三方原始 Dubbo/Feign 客户端，保持不动）
```

### 5.2 异常分级与错误码约定
| 场景 | 异常类型 | 推荐系统错误码 | 日志级别 | 预期联动行为 |
| :--- | :--- | :--- | :--- | :--- |
| 调用 `BugMetricMapper` 超时/网络/运行时异常 | `SysException`（保留 `cause`） | `RPC_BUG_METRIC_ERROR` | `ERROR`（带堆栈） | Web 经 `GlobalExceptionHandler` 脱敏；定时刷分单人隔离并告警 |
| `BugMetricMapper` 返回 `null`（空包） | `SysException` | `RPC_BUG_METRIC_EMPTY` | `ERROR` | Fail-Fast 拒绝用假 0 分覆写数据库，保留旧分并告警 |
| 调用 `AppMetricMapper` 超时/网络/运行时异常 | `SysException`（保留 `cause`） | `RPC_APP_METRIC_ERROR` | `ERROR`（带堆栈） | Web 脱敏；定时刷分单人隔离并告警 |
| `AppMetricMapper` 返回 `null` | 不抛异常，兜底空列表 | — | `WARN` | 安全视为名下暂无应用，不误报系统故障 |

### 5.3 第 4 块文件改动清单
| 模块层级 | 新增 / 修改文件（相对路径） | 核心职责 |
| :--- | :--- | :--- |
| `craftsman-infrastructure` | 新增：`gatewayimpl/rpc/BugMetricRpcClient.java` | 封装 `BugMetricMapper` 调用，异常转 `SysException`、`null` 返回值 Fail-Fast |
| `craftsman-infrastructure` | 新增：`gatewayimpl/rpc/AppMetricRpcClient.java` | 封装 `AppMetricMapper` 调用，异常转 `SysException`、`null` 返回值打 `WARN` 兜底空列表并过滤 `null` 项 |
| `craftsman-infrastructure` | 修改：`gatewayimpl/MetricGatewayImpl.java` | 改为依赖 `BugMetricRpcClient` 与 `AppMetricRpcClient`，保持网关装配逻辑简洁 |

### 5.4 第 4 块单测验收要点
- **`MetricRpcAntiCorruptionTest`（`craftsman-infrastructure`，JUnit 5）**：
  - `BugMetricMapper` 正常返回 → `BugMetricRpcClient` 与 `MetricGatewayImpl.getBugMetric` 正确组装返回；
  - `BugMetricMapper` 抛超时/运行时异常 → 包装抛出 `SysException`（错误码准确且 `getCause()` 保留原始异常）；
  - `BugMetricMapper` 返回 `null` → Fail-Fast 抛出 `SysException`（不发生套娃包装、不误算 0 分）；
  - `AppMetricMapper` 正常返回（含掺杂 `null` 元素场景） → 过滤 `null` 后正确组装 `AppMetric`；
  - `AppMetricMapper` 返回 `null` → 安全兜底返回空列表 / 空 `AppMetric`（不 NPE）；
  - `AppMetricMapper` 抛超时/运行时异常 → 包装抛出 `SysException`（保留原始 `cause`）。
