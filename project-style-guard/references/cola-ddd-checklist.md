# COLA / DDD 分层与高频踩坑检查表（供 Mode B / C 按需加载）

在 COLA / DDD 仓库中编写或审查代码时，逐项核对以下 6 个高频分界线：

## 1. 入口 vs 事件处理器
- 贴有外部接入框架注解（`@PostMapping`、`@DubboService`、`@RocketMQMessageListener`、`@KafkaListener`、`@XxlJob`）的薄入口类 → **`adapter`**。
- 不贴外部框架注解、负责收到领域事件后编排后续用例的 `XxxEventHandler` → **`app/event/handler`**。

## 2. 双向 RPC 归位
- **别人调我（Provider）**：契约接口与 `Cmd`/`Qry`/`CO` 放 **`client`**，接入实现放 **`adapter`**（或由 `app` 门面暴露）。
- **我调别人（Consumer）**：业务语义接口 `XxxGateway` 放 **`domain/gateway`**，实际 `@DubboReference` / `@FeignClient` / `RestClient` 调用及报文翻译放 **`infrastructure/gatewayimpl`**（防腐层 ACL）；对方服务的入参/出参 **绝不放进自己的 `client`**。

## 3. 校验逻辑拆层
| 校验类型 | 归属层 | 示例 |
| :--- | :--- | :--- |
| 入参格式/非空 | `client`（注解）+ `adapter`（`@Valid`） | `skuId != null`、手机号正则 |
| 幂等防重 | `adapter` / `app`（AOP `@Idempotent`） | Redis 分布式锁、幂等表 |
| 系统登录/角色鉴权 | 网关 / `adapter` | Token 校验、接口角色 |
| 查库结果判空 | `app`（`CmdExe`） | `Assert.notNull(order, ...)` |
| 业务归属与资格 | `domain` | “不能取消他人订单” |
| 核心业务/易变扩展规则 | `domain`（策略/规则链） | 满 200 减 30、状态流转合法性、叠加算价 |

## 4. 贫血 vs 充血边界（“两头留 `CmdExe`，中间进 `Entity`”）
- **留在 `app`（`CmdExe`）**：开 `@Transactional`、调 `Gateway` 查实体、判 `null`、调 `Gateway.save()`、调外部 RPC、发领域事件、组装 `CO` 返回。
- **搬进 `domain`（`Entity`）**：单实体内部状态校验、金额/分数计算、字段联动变更；用业务动词方法（如 `order.cancel(reason)`）替代裸 `setter`。
- **提升到 `domain`（`DomainService`）**：不碰 I/O，且涉及**跨多个实体协作**的纯业务规则。
- **值对象（`ValueObject`）**：无唯一 ID、看全属性判等、推荐不可变（运算返回新对象），落库时由 `Convertor` 拍平进主表列或存 JSON；普通文本字段勿过度封装。

## 5. `XxxTemplate` 与中间件工具
- `RestTemplate` / `RestClient` / `RedisTemplate` / `RocketMQTemplate` / `KafkaTemplate` / `JdbcTemplate` → 一律放 **`infrastructure`**。
- 例外：`TransactionTemplate`（编程式事务）可放 **`app`（`CmdExe`）**。

## 6. 领域事件判断 4 标准
1. **过去式命名**（如 `OrderPaidEvent`、`MetricItemCreatedEvent`，非祈使句）。
2. **具备业务语义**（排除 `RedisKeyExpiredEvent` 等纯技术事件）。
3. **存在后续联动且允许最终一致**。
4. **自包含不可变核心事实字段**（跨服务时放 `client/dto/domainevent` 供下游反序列化）。

## 7. Convertor 归层速查
- `DO ↔ Entity` → **`infrastructure/convertor`**
- `DO ↔ CO`（CQRS 读直通）→ **`infrastructure`** 或 **`app`（`QryExe`）**
- `Entity ↔ CO / Cmd` → **`app/assembler`**（若仓库已统一收拢在 `infrastructure/convertor`，遵循仓库现状）
- `CO ↔ 端专属 VO` → **`adapter`**
