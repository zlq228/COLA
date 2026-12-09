# 需求 C1 · RFC 技术方案（人机共建 · 思路你定、文档我写）

- **关联 PRD**：[01-PRD需求说明书.md](./01-PRD需求说明书.md)
- **协作方式**：你带着思路分析与拍板，AI 负责源码核验、纠偏反馈并将定稿沉淀到本文档
- **方案状态**：🔄 共建中（已确认：持久化复用方案、接口 JSON 契约、功能 3 异常兜底分工；待确认：5 层具体类设计与 `RepoUrl` 序列化方案）

---

## 一、存量设计核验结论（已对齐）

### 1.1 是否需要新建数据库表？
- **结论：不需要建新表，也不需要改任何 SQL。**
- **源码依据**：[MetricMapper.xml](../../../craftsman-infrastructure/src/main/resources/mybatis/MetricMapper.xml) 中所有指标共用同一张通用表 `metric`（列：`id, user_id, main_metric, sub_metric, metric_item, creator, modifier, gmt_create, gmt_modified, is_deleted`）。
- 开源指标落库时：`main_metric = "techInfluence"`，`sub_metric = "OpenSource"`，其余特有属性序列化为 JSON 字符串存入 `metric_item` 列；查询直接复用 `metricMapper.listBySubMetric(ownerId, SubMetricType.OpenSource.getMetricSubTypeCode())`。

### 1.2 技术影响力实体与枚举需要怎么改？
- **枚举必须新增**：[SubMetricType.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/SubMetricType.java) 新增 `OpenSource(MainMetricType.TECH_INFLUENCE, "OpenSource", "开源贡献")`。
- **主实体 [InfluenceMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/InfluenceMetric.java)**：
  - 可补充 `private OpenSourceMetric openSourceMetric;` 保持与现有 4 个子指标字段风格一致；
  - 但真正决定算分汇总的是父类 [MainMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/MainMetric.java) 中的 `List<SubMetric> subMetrics`（通过 `OpenSourceMetric` 构造器调用 `parent.addSubMetric(this)` 挂载）；
  - 总分重算时，必须在 [MetricGatewayImpl.java](../../../craftsman-infrastructure/src/main/java/com/alibaba/craftsman/gatewayimpl/MetricGatewayImpl.java) 的 `listByTechInfluence(userId)` 中实例化 `OpenSourceMetric` 并在 `switch` 分支补上 `case OpenSource:`，否则刷新总分时无法加载开源指标。

### 1.3 权重体系与三层汇总机制（已对齐）
- **现有源码机制**：
  1. **子维度层（`SubMetric.getWeight()`）**：[ATAMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/ATAMetric.java)、[PatentMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/PatentMetric.java)、[SharingMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/SharingMetric.java)、[PaperMetric.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/techinfluence/PaperMetric.java) 全部返回 `parent.getMetricOwner().getWeight().getUnanimousWeight()`（即 [Weight.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/weight/Weight.java) 中的 `100 / 100 = 1.0`，代表子指标不打折直接累加进主维度）；
  2. **主维度层（`MainMetric.getWeight()`）**：真正按员工岗位区分不同权重的地方——[DevWeight.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/weight/DevWeight.java) 给技术影响力 `30%`（`0.3`），[QAWeight.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/weight/QAWeight.java) 给 `60%`（`0.6`），[OtherWeight.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/metrics/weight/OtherWeight.java) 给 `0%`；
  3. **员工总分层（[UserProfile.java](../../../craftsman-domain/src/main/java/com/alibaba/craftsman/domain/user/UserProfile.java)）**：每个主维度得分先经 `round()` 做 `[0, 100]` 封顶保底，再乘以各自的主维度权重求和。
- **本次 `OpenSourceMetric` 实现规范**：
  - `OpenSourceMetric` 继承 `SubMetric`，重写 `getWeight()` 返回 `parent.getMetricOwner().getWeight().getUnanimousWeight()`（`1.0`）；
  - 不修改 `Weight` 抽象类及 `DevWeight / QAWeight / OtherWeight`，完全兼容现有权重模型与 [InfluenceMetricTest.java](../../../craftsman-domain/src/test/java/com/alibaba/craftsman/domain/InfluenceMetricTest.java)。

---

## 二、接口契约设计（JSON 出入参定稿）

> **设计说明（刻意优于老代码）**：老代码 `ATAMetricAddCmd` 直接把出参 `ATAMetricCO` 嵌套进写命令里，会导致入参和出参强耦合（比如查询要返回 `score` 和 `roleDesc`，但新增时用户根本不该传这两个字段）。本次 `C1` 采用更标准的 COLA 写法——**写命令 `OpenSourceMetricAddCmd` 与查询视图 `OpenSourceMetricCO` 彻底解耦，入参扁平清晰**。

### 2.1 功能 1：新增开源项目贡献指标（写操作）

- **请求方式与路径**：`POST /metrics/opensource`
- **Content-Type**：`application/json`

**请求入参 JSON（映射 `OpenSourceMetricAddCmd`）**：
```json
{
  "ownerId": "zhangsan",
  "repoName": "alibaba/COLA",
  "repoUrl": "https://github.com/alibaba/COLA",
  "starCount": 250,
  "role": "CORE"
}
```

**成功响应 JSON（COLA `Response`）**：
```json
{
  "success": true,
  "errCode": null,
  "errMessage": null
}
```

**失败响应 JSON 示例（参数校验失败 / `BizException` 业务拦截）**：
```json
{
  "success": false,
  "errCode": "OPENSOURCE_INVALID_REPO_URL",
  "errMessage": "仓库地址不合法，仅支持 https://github.com/ 或 https://gitee.com/ 开头的地址"
}
```

### 2.2 功能 2：查询员工开源项目贡献列表（CQRS 只读查询）

- **请求方式与路径**：`GET /metrics/opensource?ownerId=zhangsan`
- **查询参数（映射 `OpenSourceMetricQry`）**：`ownerId`（必填，员工 ID）

**成功响应 JSON（COLA `MultiResponse<OpenSourceMetricCO>`）**：
```json
{
  "success": true,
  "errCode": null,
  "errMessage": null,
  "data": [
    {
      "ownerId": "zhangsan",
      "repoName": "alibaba/COLA",
      "repoUrl": "https://github.com/alibaba/COLA",
      "starCount": 250,
      "role": "CORE",
      "roleDesc": "核心维护者",
      "score": 3.75
    },
    {
      "ownerId": "zhangsan",
      "repoName": "my-org/awesome-ddd",
      "repoUrl": "https://gitee.com/my-org/awesome-ddd",
      "starCount": 1200,
      "role": "OWNER",
      "roleDesc": "项目发起人",
      "score": 10.0
    }
  ]
}
```

**无数据时成功响应 JSON**：
```json
{
  "success": true,
  "errCode": null,
  "errMessage": null,
  "data": []
}
```

---

## 三、功能 3 设计：全局 Web 异常兜底（`@RestControllerAdvice`）

### 3.1 与现有 `@CatchAndLog` 的职责边界（为什么不重复？）
- **`@CatchAndLog`（在 `app` 层 `MetricsServiceImpl` 上）**：通过 AOP 拦截进入应用服务之后的 `BizException` / `SysException` / 未知异常（源码见 [CatchLogAspect.java](../../../../../cola-components/cola-component-catchlog-starter/src/main/java/com/alibaba/cola/catchlog/CatchLogAspect.java)）。
- **`@RestControllerAdvice`（在 `adapter/advice/` 下）**：守在 **HTTP 入口最外层**，专门拦截那些**压根还没走到 `MetricsServiceImpl` 就已经在 Spring MVC 门口炸掉的异常**，同时充当 Web 层最后一道脱敏兜底防线。

### 3.2 建议新建类与拦截矩阵
- **类路径**：`craftsman-adapter/src/main/java/com/alibaba/craftsman/advice/GlobalExceptionHandler.java`
- **注解**：`@RestControllerAdvice` + `@Slf4j`

| 捕获异常类型 | 触发场景举例 | 日志级别 | 返回结果（统一 COLA `Response`） |
| :--- | :--- | :--- | :--- |
| `MethodArgumentNotValidException` | `POST` 请求体带 `@Valid`，`ownerId` 或 `repoName` 为空 | `WARN` | `Response.buildFailure("PARAM_INVALID", 首个字段校验提示)` |
| `MissingServletRequestParameterException` / `ConstraintViolationException` | `GET /metrics/opensource` 漏传 `ownerId` 参数 | `WARN` | `Response.buildFailure("PARAM_INVALID", "缺少必填参数: ...")` |
| `HttpMessageNotReadableException` | 前端传入非法 JSON 语法或 `starCount` 传了字符串 `"abc"` | `WARN` | `Response.buildFailure("PARAM_INVALID", "请求体格式错误")` |
| `BizException` | 在进入 `ServiceImpl` 之前或绕过 `@CatchAndLog` 抛出的业务异常 | `WARN` | `Response.buildFailure(e.getErrCode(), e.getMessage())` |
| `SysException` | 系统级技术异常（DB/RPC 故障） | `ERROR`（打完整堆栈） | `Response.buildFailure("SYS_ERROR", "系统繁忙，请稍后重试")`（对前端脱敏） |
| `Exception`（兜底） | 所有未预期异常（如 `NullPointerException`） | `ERROR`（打完整堆栈） | `Response.buildFailure("UNKNOWN_ERROR", "系统繁忙，请稍后重试")`（对前端脱敏） |

---

## 四、五层改动与新建类清单（待下一步和你对齐定稿）

### 4.1 `craftsman-client`（对外契约层）
- （待你提出初步想法后，我来评审并补充定稿）

### 4.2 `craftsman-domain`（核心领域层）
- （待对齐：`OpenSourceMetric`、`OpenSourceMetricItem`、`RepoUrl` 值对象、`ContributionRole` 枚举）
- **待敲定关键问题**：`RepoUrl` 值对象在 `metric_item` JSON 中是存成扁平字符串 `"https://..."` 还是嵌套对象 `{"url":"https://..."}`？查询时怎么还原出 `score` 和 `roleDesc`？

### 4.3 `craftsman-infrastructure`（基础设施层）
- （待对齐：`MetricGatewayImpl.listByTechInfluence()` 改动、`MetricConvertor` 是否需要改动）

### 4.4 `craftsman-app`（应用编排层）
- （待对齐：`OpenSourceMetricAddCmdExe`、`OpenSourceMetricQryExe`、`OpenSourceMetricAssembler`、`MetricsServiceImpl`）

### 4.5 `craftsman-adapter`（入口适配层）
- `MetricsController` 新增 `POST /metrics/opensource` 与 `GET /metrics/opensource`；
- `advice/GlobalExceptionHandler`（见第三节定稿）。

---

## 五、测试计划（待五层类清单定稿后补全）

- （待补充：`craftsman-domain` 纯内存单测清单 + `craftsman-app` Mockito 单测清单）
