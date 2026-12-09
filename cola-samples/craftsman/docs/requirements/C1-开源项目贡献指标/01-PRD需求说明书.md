# 需求 C1 · PRD 需求说明书：新增“开源项目贡献指标（OpenSourceMetric）”

- **需求编号**：`C1`
- **所属项目**：`cola-samples/craftsman`
- **需求类型**：存量项目新增完整垂直切片（读 + 写 + 异步刷新总分 + Web 异常兜底）
- **你的角色**：新入职后端研发工程师
- **评审人**：Tech Lead（AI）
- **前置总纲**：[COLA-DDD-古法编程实战总方案.md](../../COLA-DDD-古法编程实战总方案.md)

---

## 一、业务背景

当前工程师工匠精神评估系统（`craftsman`）的四大主维度中，**技术影响力（`TECH_INFLUENCE`）**目前仅包含 4 个子指标：ATA 文章（`ATA`）、技术分享（`Sharing`）、专利（`Patent`）、论文（`Paper`）。

随着团队鼓励工程师参与外部开源社区建设，现需在**技术影响力（`TECH_INFLUENCE`）**主维度下，新增第 5 个子指标——**开源项目贡献指标（`OpenSource`）**。员工可以录入自己参与的开源项目并按既定规则自动计分，新录入指标后自动触发员工总分重算；同时前端页面需要能够按员工 ID 查询其已录入的全部开源贡献列表。

---

## 二、功能需求明细

### 功能 1：新增开源项目贡献指标（写操作）

#### 1.1 接口期望
- **HTTP 入口**：`POST /metrics/opensource`
- **请求体（JSON）**：包含录入人 ID（`ownerId`）、仓库名称（`repoName`）、仓库地址（`repoUrl`）、Star 数量（`starCount`）、贡献角色（`role`）
- **返回结构**：COLA 统一 `Response`（成功返回成功态，业务/校验失败返回明确 `errCode` 与 `errMessage`）

#### 1.2 字段与校验规则（请自行区分哪些归门口格式校验，哪些归 `domain` 业务红线）
| 字段名 | 类型 | 业务含义 | 校验与约束规则 |
| :--- | :--- | :--- | :--- |
| `ownerId` | `String` | 指标归属员工 ID | 必填，非空字符串 |
| `repoName` | `String` | 开源仓库名称（如 `alibaba/COLA`） | 必填，非空字符串，长度不超过 100 |
| `repoUrl` | `String` | 开源仓库链接 | 必填，**必须建模为不可变值对象 `RepoUrl`**；仅允许以 `https://github.com/` 或 `https://gitee.com/` 开头的合法仓库地址，否则抛出业务异常 |
| `starCount` | `int` | 仓库当前 Star 数 | 不能小于 `0`；小于 `0` 必须由领域层拦截并抛出业务异常 |
| `role` | `String` / 枚举 | 贡献角色 | 仅允许 3 种枚举值：`OWNER`（项目发起人）、`CORE`（核心维护者）、`CONTRIBUTOR`（普通贡献者）；传入未知角色必须抛出业务异常 |

#### 1.3 核心计分与权重规范（产品明确规则，必须内聚在 `domain` 层）
单条开源项目贡献记录与汇总得分按以下 4 级规范计算：
1. **单条记录基础分**：每 `100` 个 Star 得 `1.0` 分（支持小数，例如 `250` Star 基础分为 `2.5` 分，`0` Star 为 `0.0` 分）；
2. **角色加成系数**：
   - `OWNER` / `CORE`：基础分 × `1.5`；
   - `CONTRIBUTOR`：基础分 × `1.0`；
3. **单仓库得分封顶**：无论 Star 多高、是否加成，**单个开源仓库最高封顶 `10.0` 分**；
4. **子维度与主维度权重规范（产品拍板）**：
   - **子维度权重固定为 `1.0`**：与同属技术影响力的 `ATA / Patent / Sharing / Paper` 保持一致（直接复用 `Weight.getUnanimousWeight()` = `1.0`），即员工名下所有开源仓库得分累加后，按 `1.0` 权重直接并入 `InfluenceMetric`（技术影响力）得分，不拆分子维度百分比，也不改动原有 4 大主维度的岗位权重占比；
   - **主维度封顶与岗位权重复用现有体系**：`InfluenceMetric` 汇总得分进入 `UserProfile.calculateTotalScore()` 后，自动适用现有规则——主维度最高封顶 `100` 分、最低 `0` 分，再乘以岗位权重（开发 `DevWeight` 占 `30%`，测试 `QAWeight` 占 `60%`，非技术 `OtherWeight` 占 `0%`）；
   - **端到端算分示例**：某开发工程师（`DevWeight`，技术影响力主权重 `0.3`）其他影响力指标为 `0`，录入了 2 个开源仓库（`250` Star `CORE` → `3.75` 分；`1200` Star `OWNER` → 封顶 `10.0` 分），则：
     - `OpenSourceMetric` 得分 = `3.75 + 10.0 = 13.75`；
     - `InfluenceMetric` 得分 = `13.75 × 1.0 = 13.75`；
     - 贡献给 `UserProfile.totalScore` 的分值 = `round(13.75) × 0.3 = 4.125`。
5. **总分刷新与事件联动**：
   - 当员工触发“刷新总分（`RefreshScoreCmd`）”时，`MetricGatewayImpl.listByTechInfluence(userId)` 必须能正确加载并还原出该员工的开源指标，纳入 `InfluenceMetric` 和 `UserProfile.totalScore` 计算；
   - 新增开源指标落库后，必须**复用现有领域事件机制**（`MetricItemCreatedEvent` → `MetricItemCreatedHandler`）自动联动触发员工总分刷新。

---

### 功能 2：查询员工开源项目贡献列表（只读查询 · CQRS）

#### 2.1 接口期望
- **HTTP 入口**：`GET /metrics/opensource?ownerId={ownerId}`
- **返回结构**：COLA 统一 `MultiResponse<OpenSourceMetricCO>`

#### 2.2 展示与架构要求
1. 必须采用 **COLA 轻量级 CQRS 读直通**（在 `app` 层的 `QryExe` 直接通过 `MetricMapper` 查询 `MetricDO` 并转换输出，不绕行加载完整 `UserProfile` 聚合根）；
2. 返回的 `OpenSourceMetricCO` 需面向前端展示友好，至少包含：`ownerId`、`repoName`、`repoUrl`、`starCount`、`role`、`roleDesc`（如 `"核心维护者"`）、`score`（本条记录的计算得分）；
3. 严禁把 `MetricDO` 直接返回给前端，且要求在 `app` 层通过独立的 `Assembler` 完成展示对象的拼装转换。

---

### 功能 3：补齐 `craftsman-adapter` 全局 Web 异常处理（工程健壮性）

目前 `craftsman-adapter` 中没有任何全局异常兜底处理器。请新增 `advice/` 包下的全局异常处理类（`@RestControllerAdvice`）：
1. 捕获参数校验异常（如 `MethodArgumentNotValidException` / `ConstraintViolationException`）→ 返回统一的失败 `Response`（带明确错误码，不暴露内部堆栈）；
2. 捕获 `BizException` → 记录业务日志（`WARN/INFO`），返回 `Response.buildFailure(errCode, errMessage)`；
3. 捕获 `SysException` 或未预期 `Exception` → 记录错误堆栈（`ERROR`），向前端脱敏返回“系统繁忙，请稍后重试”。

---

## 三、架构硬约束（Tech Lead 评审红线）

本次开发必须严格遵守以下 COLA 工程约束，Code Review 逐条检查：
1. **模块依赖零违规**：`craftsman-domain/pom.xml` 与 `craftsman-client/pom.xml` **绝对不允许新增任何内部模块或外部数据库/Web 框架依赖**；
2. **禁止无脑 `BeanUtils.copyProperties` 糊弄值对象**：领域模型中的 `RepoUrl` 和贡献角色枚举必须是强类型，认真思考它落库 JSON 序列化与反序列化还原时的清晰处理方式；
3. **对外错误码契约**：在 `craftsman-client` 定义本需求对外公开的错误码枚举（如 `OpenSourceErrorCode`），明确非法 URL、负 Star、非法角色等错误码；
4. **入口极薄**：`MetricsController` 仅做路由接收与参数校验触发（`@Valid`），绝不出现任何计分逻辑或 `Mapper` 注入；
5. **纯内存单测先行**：编写完 `domain` 层后，必须先编写不启动 Spring、不连数据库的纯内存单元测试验证所有业务规则与边界。

---

## 四、给新人的存量代码参考入口（请先自己顺一遍链路！）

动手写《技术方案 RFC》前，请自己先在 IDEA 里从外到内读一遍现有 `ATAMetric` 的完整垂直切片，摸清老项目的命名、序列化与事件机制：
- 入口层：[MetricsController.java](../../../craftsman-adapter/src/main/java/com/alibaba/craftsman/web/MetricsController.java)
- 契约层：`craftsman-client/.../api/MetricsServiceI.java`、[ATAMetricAddCmd.java](../../../craftsman-client/src/main/java/com/alibaba/craftsman/dto/ATAMetricAddCmd.java)、`ATAMetricQry.java`、`ATAMetricCO.java`
- 应用层：[MetricsServiceImpl.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/service/MetricsServiceImpl.java)、[ATAMetricAddCmdExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/ATAMetricAddCmdExe.java)、[ATAMetricQryExe.java](../../../craftsman-app/src/main/java/com/alibaba/craftsman/command/query/ATAMetricQryExe.java)、`MetricItemCreatedHandler.java`
- 领域层：[SubMetricType.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/SubMetricType.java)、[ATAMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/ATAMetric.java)、[ATAMetricItem.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/ATAMetricItem.java)、`InfluenceMetric.java`
- 基础设施层：[MetricGatewayImpl.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/MetricGatewayImpl.java)、`MetricConvertor.java`

---

## 五、前置本地环境说明（已实测）

实测当前直接运行 `mvn test -pl craftsman-domain` 会提示找不到 `com.alibaba.cola:cola-components-bom:pom:5.x-SNAPSHOT`。
**原因**：本地尚未将同仓库下的 `cola-components` 安装到本地 `.m2` 仓库。
**解决方法**（开工编码前只需执行一次）：
```bash
cd <COLA_REPO>/cola-components
mvn clean install -DskipTests
```
安装完成后，再在 `cola-samples/craftsman` 下即可秒跑：
```bash
mvn test -pl craftsman-domain
```

---

## 六、验收标准（DoD）

1. 完成 [02-RFC技术方案.md](./02-RFC技术方案.md) 并通过 Tech Lead 评审；
2. 全部 5 层新增/修改代码符合 COLA 依赖规范，能顺利编译通过；
3. `craftsman-domain` 单元测试覆盖并全部绿灯通过：
   - 普通贡献者 `250` Star → `2.5` 分；
   - 核心维护者 `250` Star → `3.75` 分；
   - 发起人 `1000` Star → 封顶 `10.0` 分（不能算成 `15.0`）；
   - `0` Star → `0.0` 分；
   - 负 Star（`-1`）→ 抛 `BizException`；
   - 非法仓库地址（如 `http://evil.com/abc` 或空串）→ `RepoUrl` 抛 `BizException`；
   - 合法 GitHub 与 Gitee 地址 → 正常构造且 `RepoUrl` 值判等成立；
   - JSON 序列化/反序列化（`toJsonString()` 与 `valueOf(json)`）往返无损；
   - `InfluenceMetric` 包含 `OpenSourceMetric` 后总分汇总正确；
4. `app` 层（可用 Mockito Mock `MetricGateway` / `MetricMapper`）编写 `OpenSourceMetricAddCmdExe` 与 `OpenSourceMetricQryExe` 单测验证编排与读直通逻辑；
5. 通过 Tech Lead 基于 `git diff` 的最终 Code Review，并将暴露的卡点沉淀至 `03-CR与复盘记录.md`。
