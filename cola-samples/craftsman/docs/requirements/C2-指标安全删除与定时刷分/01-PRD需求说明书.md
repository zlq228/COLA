# 需求 C2 · PRD 需求说明书：指标安全删除联动重算 + 定时全员刷分与 RPC 防腐

- **需求编号**：`C2`
- **所属项目**：`cola-samples/craftsman`
- **需求类型**：修补存量真 Bug + 领域事件闭环 + `adapter/job` 多入口扩展 + `infra/rpc` 异常防腐
- **你的角色**：新入职后端研发工程师
- **评审人**：Tech Lead（AI）
- **前置总纲**：[COLA-DDD-古法编程实战总方案.md](../../COLA-DDD-古法编程实战总方案.md)

---

## 一、业务背景与存量代码真实痛点

在完成 `C1`（开源项目贡献指标读写闭环）后，团队在代码走查与线上演练中暴露出 `craftsman` 现有核心链路上的 **4 个真实工程缺陷**：

1. **指标删除链路裸奔（安全与数据一致性双漏洞）**：
   - 现有 [MetricDeleteCmdExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/MetricDeleteCmdExe.java) 仅 28 行，直接执行 `metricGateway.delete(cmd.getMetricId(), cmd.getOperater())`：
     - **未校验指标是否存在**：传入不存在或已删除的 `metricId` 也会返回成功；
     - **无任何归属权限拦截**：任何人拿到一条指标 ID 都能把同事的绩效指标删掉；
     - **删完未触发总分重算**：删除指标后员工总分仍停留在旧值，数据失真；
     - [MetricsController.java](../../../craftsman-adapter/src/main/java/com/alibaba/craftsman/web/MetricsController.java) 目前也未提供删除指标的 HTTP 入口。

2. **领域事件机制处于“半成品空转”状态**：
   - [DomainEventPublisher.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/common/event/DomainEventPublisher.java) 的 `publish(Object domainEvent)` 方法体为空（仅有一行被注释掉的 `//eventBus.fire(domainEvent);`）；
   - [MetricItemCreatedHandler.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/event/handler/MetricItemCreatedHandler.java) 既未标注 `@Component`，也未标注 Spring `@EventListener`，事件监听根本未被触发；
   - 删除场景更是完全缺少对应的领域事件与事件处理器。
3. **缺少定时全员刷分能力**：
   - [RefreshScoreCmdExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/RefreshScoreCmdExe.java) 当前仅支持单人手动刷新。由于 Bug 指标（`BugMetric`）和应用代码质量指标（`AppMetric`）来自外部系统动态变化，系统需要一个每日定时调度任务，在凌晨自动对全员执行总分刷新；并且**单人刷新失败绝不能导致整个批次中断**。
4. **外部 RPC 调用缺少防腐与异常分级**：
   - [MetricGatewayImpl.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/MetricGatewayImpl.java) 中 `getBugMetric()` 与 `getAppMetric()` 直接裸调外部 [BugMetricMapper.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/rpc/BugMetricMapper.java) 和 [AppMetricMapper.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/rpc/AppMetricMapper.java)，未做超时/异常捕获、空指针防御及 `SysException` 统一包装，下游一旦抖动会直接向上穿透原始底层异常。

本次需求 `C2` 要求一次性补齐上述 4 块能力，同时重点实操以下薄弱点与 COLA 高频子包：
- `app/validator`（查库判空） vs `domain/domainservice`（跨实体业务归属校验）
- `client/dto/domainevent` + `infra/common/event` + `app/event/handler`（领域事件防串台与进程内闭环）
- `adapter/job`（定时调度薄入口） + 批处理单人失败隔离
- `infrastructure/gatewayimpl/rpc`（外部 RPC 异常防腐与 `SysException` / `BizException` 严格分级）

---

## 二、功能需求明细

### 功能 1：指标安全删除（前置存在性校验 + 跨实体归属权限红线）

#### 1.1 接口与上下文期望
- **HTTP 入口**：在 `MetricsController` 新增 `DELETE /metrics/{metricId}`（操作人上下文通过请求头或参数透传并组装为 `UserContext` 写入 `MetricDeleteCmd`，具体传参方式在 RFC 中对齐）；
- **命令契约**：复用并扩展 [MetricDeleteCmd.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/dto/MetricDeleteCmd.java)，引入存量已有的 [UserContext.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/context/UserContext.java) 透传操作人身份（注意兼容存量 `operater` 字段，避免破坏旧代码或测试）；
- **返回结构**：COLA 统一 `Response`。

#### 1.2 校验分层规则（核心训练点：严禁把查库判空和领域归属规则糊成一团）
1. **前置查库判空（归 `app/validator`）**：
   - 校验 `metricId` 与操作人身份非空；
   - 查库确认目标指标是否存在（未逻辑删除，存量 `MetricMapper` 已有 `getById`）；不存在时抛出 `BizException`（明确提示“指标不存在或已被删除”）；
   - 查库确认操作人（以及需要比对部门时的指标归属人）员工档案 `UserProfile` 是否存在；不存在时抛出 `BizException`。
2. **跨实体业务归属校验（归 `domain/domainservice`）**：
   - 新增领域服务（如 `MetricPermissionDomainService`），执行纯内存业务规则判定——**仅允许以下两类人员删除该指标**：
     1. **指标本人**：操作人 `userId` 等于该指标归属人 `ownerId`；
     2. **同部门主管**：操作人档案满足“是主管”（存量源码约定 `UserProfile.isManager` 为 `"y"`，不区分大小写）**且**操作人与指标归属人同属一个部门（`dep` 非空且一致）；
   - 除以上两种情况外（如普通员工删除他人指标、非同部门主管跨部门删除），一律判定越权并抛出 `BizException`（明确提示无权删除他人指标）。
   - **务实边界**：不引入复杂 RBAC 权限表，不搞多层组织树递归，保持规则清晰可测。

---

### 功能 2：删除领域事件与联动刷总分（接活事件机制）

#### 2.1 领域事件定义（归 `client/dto/domainevent`）
- 新增独立事件类 `MetricItemDeletedEvent`（过去式命名，独立 Class，绝不与 `MetricItemCreatedEvent` 共用类或直接发布裸 `String`，防止 Spring 事件串台）；
- 至少包含核心不可变业务事实字段：`metricId`（被删除指标 ID）、`userId`（被删指标归属员工 ID，用于联动重算该员工总分）、`operator`（执行删除的操作人 ID）。

#### 2.2 事件发布与消费闭环
1. **接活 [DomainEventPublisher.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/common/event/DomainEventPublisher.java)**：
   - 基于 Spring 进程内 `ApplicationEventPublisher` 实现真正的事件发布（保持 `DomainEventPublisher` 门面抽象，未来切 RocketMQ/Kafka 时上层业务代码零改动）；
2. **指标删除成功后发布事件**：
   - 目标指标完成逻辑删除后，发布 `MetricItemDeletedEvent`；
3. **新增事件处理器（归 `app/event/handler`）**：
   - 新增 `MetricItemDeletedHandler`，监听 `MetricItemDeletedEvent`，组装 `RefreshScoreCmd(event.getUserId())` 并调用 `UserProfileServiceI.refreshScore(cmd)` 触发该员工总分重算；
   - **注意**：`app/event/handler` 属于进程内事件编排处理器，使用 Spring `@EventListener`（或在带事务场景下使用 `@TransactionalEventListener`），**不贴任何外部 MQ 消费注解**；
   - 顺手评估是否将存量“失联”的 [MetricItemCreatedHandler.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/event/handler/MetricItemCreatedHandler.java) 一并接活（在 RFC 中拍板）。

---

### 功能 3：`adapter/job` 定时全员刷分（薄入口 + 单人失败隔离）

#### 3.1 定时调度入口（归 `adapter/job`）
- 在 `craftsman-adapter` 新增 `job/` 子包与定时调度入口类 `DailyScoreRefreshJobHandler`；
- 使用 Spring `@Scheduled` 声明每日定时调度（如每日凌晨 2:00 `cron = "0 0 2 * * ?"`，支持通过配置覆盖或直接方法调用测试）；
- **极薄入口红线**：`DailyScoreRefreshJobHandler` 仅负责记录任务触发日志、组装批量刷分命令并转调 `UserProfileServiceI`；**严禁在 `adapter/job` 中注入 `UserProfileMapper` / `UserProfileGateway`，严禁在 Job 类中写循环遍历与异常隔离逻辑**。

#### 3.2 批量刷分应用编排（归 `client` + `app/command`）
- 在 `UserProfileServiceI` 扩展批量刷分接口（如 `refreshAllScore(RefreshAllScoreCmd cmd)`），由 `RefreshAllScoreCmdExe` 执行编排：
  1. 获取全量有效员工列表（`is_deleted = 'n'`）；
  2. 逐个员工执行单人总分重算；
  3. **单人失败隔离（核心验收红线）**：
     - 任一员工刷新失败（无论是 `BizException`、`SysException` 还是未预期异常，或单人返回失败 `Response`），都必须捕获/识别并记录 `ERROR/WARN` 日志与失败用户 ID，**绝不能中断整个批处理循环**，确保后续其余员工继续正常刷分；
  4. 批处理结束后输出/返回清晰的统计汇总（总人数、成功数、失败数、失败用户 ID 列表，具体返回体在 RFC 中拍板）。

---

### 功能 4：`infrastructure/gatewayimpl/rpc` 外部 RPC 异常防腐

#### 4.1 覆盖范围
- `MetricGatewayImpl.getBugMetric(String userId)` → 调外部 `BugMetricMapper.getByUserId(userId)`
- `MetricGatewayImpl.getAppMetric(String userId)` → 调外部 `AppMetricMapper.listByUserId(userId)`

#### 4.2 防腐与异常分级规则
1. **异常捕获与统一包装为 `SysException`**：
   - 调用外部 `BugMetricMapper` / `AppMetricMapper` 时，捕获所有外部通信/超时/运行时异常；
   - 记录带 `userId` 和外部系统标识的 `ERROR` 日志，保留原始异常堆栈（`cause`）；
   - 统一抛出 COLA 的 `SysException`（带明确系统错误码与可读描述），向上传递；
2. **返回值空安全保护**：
   - 防御外部 RPC 返回 `null` 导致的 `NullPointerException`（`BugMetricDO == null` 与 `List<AppMetricDO> == null` 的具体容错策略在 RFC 中拍板）；
3. **异常分级红线**：
   - 业务校验失败（指标不存在、无权删除）→ `BizException`（`WARN` 日志，不触发系统故障告警）；
   - 外部 RPC 故障（超时、连接拒绝、序列化失败）→ `SysException`（`ERROR` 日志，需告警，Web 层由 `C1` 完成的 `GlobalExceptionHandler` 自动脱敏返回“系统繁忙，请稍后重试”）。

---

## 三、架构硬约束（Tech Lead 评审红线）

本次开发必须严格遵守以下 COLA 工程约束，Code Review 逐条核对：
1. **模块依赖零违规**：`craftsman-domain/pom.xml` 与 `craftsman-client/pom.xml` 不新增任何反向内部依赖或数据库/Web 框架依赖；
2. **校验严格拆层**：查库判空放 `app/validator`，跨实体业务归属规则放 `domain/domainservice`（纯内存、无 DB 依赖、可直接单测）；
3. **领域事件规范**：过去式独立事件类放 `client/dto/domainevent`，发布抽象在 `infra/common/event`，处理器在 `app/event/handler`，绝不混用事件类导致串台；
4. **`adapter/job` 极薄**：定时任务类只调 `UserProfileServiceI`，不注入 `Mapper`/`Gateway`，不写批处理循环；
5. **异常严格分级**：清晰区分 `BizException` 与 `SysException`，`infrastructure` 防腐层不吞掉异常也不向上泄漏底层原始异常；
6. **保持务实，不过度设计**：不引入多余的外部中间件依赖（如真接 XXL-JOB 或 RocketMQ），用 Spring 原生能力跑通完整架构闭环与可实测单测。

---

## 四、给新人的存量代码参考入口（请先自己顺一遍链路！）

动手讨论《技术方案 RFC》前，请先读一遍以下与 `C2` 直接相关的存量文件：
- 删除链路现状：[MetricDeleteCmd.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/dto/MetricDeleteCmd.java)、[CommonCommand.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/dto/CommonCommand.java)、[UserContext.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/context/UserContext.java)、[MetricDeleteCmdExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/MetricDeleteCmdExe.java)、[MetricMapper.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/database/MetricMapper.java)
- 事件机制现状：[MetricItemCreatedEvent.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/dto/domainevent/MetricItemCreatedEvent.java)、[DomainEventPublisher.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/common/event/DomainEventPublisher.java)、[MetricItemCreatedHandler.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/event/handler/MetricItemCreatedHandler.java)
- 刷分与档案链路：[UserProfileServiceI.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/api/UserProfileServiceI.java)、[UserProfileServiceImpl.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/service/UserProfileServiceImpl.java)、[RefreshScoreCmdExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/RefreshScoreCmdExe.java)、[UserProfile.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/user/UserProfile.java)、[UserProfileGateway.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/gateway/UserProfileGateway.java)、[UserProfileMapper.xml](../../../craftsman-infrastructure/src/main/resources/mybatis/UserProfileMapper.xml)
- 外部 RPC 与网关：[MetricGateway.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/gateway/MetricGateway.java)、[MetricGatewayImpl.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/MetricGatewayImpl.java)、[BugMetricMapper.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/rpc/BugMetricMapper.java)、[AppMetricMapper.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/rpc/AppMetricMapper.java)

---

## 五、验收标准（DoD）

1. 完成 [02-RFC技术方案.md](./02-RFC技术方案.md) 关键决策对齐并由 Tech Lead 评审通过；
2. 全部 5 层新增/修改代码由你亲手编写完成，符合 COLA 依赖规范，全部模块编译通过；
3. 单元测试全面覆盖并实测绿灯通过（不依赖外部 MySQL/中间件即可运行）：
   - **领域归属规则纯内存单测（`craftsman-domain`）**：
     - 本人删除自己指标 → 放行；
     - 同部门主管（`isManager = "y"`）删除下属指标 → 放行；
     - 同部门普通同事（`isManager = "n"`）删除他人指标 → 抛 `BizException`；
     - 其他部门主管跨部门删除他人指标 → 抛 `BizException`；
   - **安全删除与事件联动单测（`craftsman-app`）**：
     - 删除不存在指标 → 校验拦截抛 `BizException`，不执行删除、不发事件；
     - 越权删除 → 领域服务拦截抛 `BizException`，不执行删除、不发事件；
     - 本人/同部门主管合法删除 → 执行删除、发布 `MetricItemDeletedEvent`，`MetricItemDeletedHandler` 收到事件并触发 `refreshScore` 重算总分；
   - **定时全员刷分与单人失败隔离单测（`craftsman-app` & `craftsman-adapter`）**：
     - 批量刷新 3 个员工，其中第 2 个员工发生 `SysException`（模拟 RPC 超时）或 `BizException` → 第 1 和第 3 个员工正常刷分成功，批次不中断，汇总统计准确（成功 2、失败 1、记录失败用户 ID）；
     - `DailyScoreRefreshJobHandler` 调用正确转发给 `UserProfileServiceI`；
   - **外部 RPC 防腐单测（`craftsman-infrastructure`）**：
     - `BugMetricMapper` 抛出超时/运行时异常 → `MetricGatewayImpl.getBugMetric` 包装抛出 `SysException`（保留原始 cause）；
     - `AppMetricMapper` 抛出超时/运行时异常 → `MetricGatewayImpl.getAppMetric` 包装抛出 `SysException`（保留原始 cause）；
     - 下游返回 `null` 的防御性边界行为符合 RFC 定稿约定；
4. 通过 Tech Lead 基于 `git diff` 的最终 Code Review，新暴露的卡点沉淀至薄弱点清单，并按规范在独立分支 `feat/c2-...` 完成交付。
