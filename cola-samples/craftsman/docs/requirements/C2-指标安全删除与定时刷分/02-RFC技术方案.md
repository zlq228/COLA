# 需求 C2 · RFC 技术方案（人机共建 · 思路你定、文档我写）

- **关联 PRD**：[01-PRD需求说明书.md](./01-PRD需求说明书.md)
- **协作方式**：你带着思考来捋链路、提方案、做拍板；AI 负责核验真实源码、纠偏排雷，并由 AI 代笔把定稿沉淀进本文档
- **方案状态**：
  - ✅ **第 1 块（指标安全删除链路）**：已定稿，可按“先内后外”顺序动手编码
  - ⬜ **第 2 块（删除领域事件联动刷总分）**：待第 1 块完成后对齐
  - ⬜ **第 3 块（`adapter/job` 定时全员刷分与单人失败隔离）**：待对齐
  - ⬜ **第 4 块（`infra/rpc` 外部 RPC 异常防腐）**：待对齐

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

## 三、第 2 ~ 4 块待讨论决策（暂缓，第 1 块完成后逐块对齐）

- **第 2 块（删除领域事件联动刷总分）**：`MetricItemDeletedEvent` 定义、发布位置（`MetricDeleteCmdExe` vs `MetricGatewayImpl`）、接活 `DomainEventPublisher`（Spring `ApplicationEventPublisher`）、`MetricItemDeletedHandler`（`@EventListener` vs `@TransactionalEventListener`）及是否顺手接活 `MetricItemCreatedHandler`。
- **第 3 块（`adapter/job` 定时全员刷分与单人失败隔离）**：`DailyScoreRefreshJobHandler` 薄入口、`UserProfileMapper` 全员查询、`RefreshAllScoreCmdExe` 单人异常隔离（避开 `@CatchAndLog` 吞异常坑）与统计返回、`UserProfileMapper.xml` 0 分更新老坑修复。
- **第 4 块（`infra/rpc` 外部 RPC 异常防腐）**：`BugMetricMapper` / `AppMetricMapper` 调用异常统一包装 `SysException` 与 `null` 返回值兜底策略。
