# `AGENTS.md` 精炼模板（供 Mode A 参考）

> 编写原则：只写**看一眼目录/配置文件看不出来的约定、架构红线、标杆类路径与原因取舍**。全文建议控制在 **80~150 行**，避免沦为无人能读完的长篇文档。

```markdown
# AGENTS.md · 项目架构与编码规范

## 1. 项目概览
- **架构风格**：<例如：Alibaba COLA v5 多模块 DDD 分层 / 单模块轻量分包 / 传统 MVC>
- **技术栈**：<例如：Java 17 / Spring Boot 3.2 / MyBatis / Maven 3.9>
- **常用验证命令**：
  - 编译：`<例如：mvn -DskipTests compile>`
  - 核心单测：`<例如：mvn test -pl xxx-domain>`
  - 架构守护：`<例如：mvn test -Dtest=CleanArchTest>`

## 2. 模块分层与真实依赖方向
> 以实际 `pom.xml` / 构建文件为准，严禁新增未授权的跨层依赖或循环依赖。

| 模块 / 顶层包 | 角色定位 | 允许依赖的内部模块 | 标杆文件（写前先看） |
| :--- | :--- | :--- | :--- |
| `xxx-adapter` | 外部流量入口（HTTP / RPC Provider / MQ Consumer / Job） | `xxx-app` | `<真实路径>` |
| `xxx-client` | 对外静态契约（打 jar 给上游引） | **无** | `<真实路径>` |
| `xxx-app` | 应用编排（门面 / CmdExe / QryExe / EventHandler） | `xxx-client`, `xxx-infrastructure` | `<真实路径>` |
| `xxx-domain` | 核心领域（充血 Entity / VO / DomainService / Gateway 接口） | **无** | `<真实路径>` |
| `xxx-infrastructure` | 基础设施（GatewayImpl / Mapper / RPC Client / Convertor / DO） | `xxx-domain`, `xxx-client` | `<真实路径>` |
| `start` | 启动类、环境配置与打包入口 | `xxx-adapter` | `<真实路径>` |

> 例外说明：<例如：`app` 依赖 `infrastructure` 仅用于 CQRS 纯读直通（`QryExe` 直调 `Mapper`）；写操作 `CmdExe` 必须经 `domain` 与 `Gateway` 接口。>

## 3. 对象后缀与 Convertor 归层约定
| 后缀 | 含义 | 所在层 / 子包 | 标杆类 |
| :--- | :--- | :--- | :--- |
| `Cmd` | 写命令入参（别人调我） | `client/dto` | `<类名>` |
| `Qry` | 读查询入参（别人调我） | `client/dto` | `<类名>` |
| `CO` | 对外返回客户端对象 | `client/dto/clientobject` | `<类名>` |
| `Event` | 过去式领域事件（MQ 消息体） | `client/dto/domainevent` | `<类名>` |
| *(无后缀)* | 充血领域实体 / 值对象 | `domain/<biz>` | `<类名>` |
| `DO` | 数据库表 / 外部 RPC 原始报文 | `infrastructure/gatewayimpl/**/dataobject` | `<类名>` |

- **Convertor / Assembler 归层**：遵循“谁同时依赖两边就放谁家”——`DO ↔ Entity` 放 `infrastructure/convertor`；`Entity ↔ CO` 放 `app/assembler`（若本仓集中在 `infrastructure/convertor`，按现状注明）；`CO ↔ 端专属 VO` 放 `adapter`。
- **转换方式**：<例如：手写静态 `Convertor` 方法 / MapStruct；避免在复杂嵌套对象上盲用 `BeanUtils.copyProperties`。>

## 4. 编码惯例（写代码前对齐）
- **依赖注入**：<例如：优先构造器注入 / 沿用当前模块 `@Resource` 习惯>
- **Lombok**：<例如：DTO/Entity 允许 `@Data` + `@Slf4j`；值对象优先不可变>
- **参数校验**：入参格式校验（`@NotNull`/`@NotBlank`）放 `Cmd`/`adapter`；查库结果判空放 `app`（`CmdExe`）；业务规则校验放 `domain`。
- **事务边界**：`@Transactional` 挂在 `app` 层写用例 `CmdExe` 上，避免放在 `adapter` 或 `domain`。
- **异常与日志**：业务可预期失败抛 `BizException`（不告警）；技术故障抛 `SysException`（告警）；门面 `XxxServiceImpl` 统一挂 `@CatchAndLog`。
- **错误码**：<例如：对外契约错误码放 `client/.../ErrorCode`；内部自用放 `domain`，不让 `domain` 反向依赖 `infrastructure`。>
- **历史混用说明**：<例如：老代码 `FooServiceImpl` 仍使用 `FooDTO`，新代码统一使用 `Cmd`/`CO`，切勿顺手重构无关老类。>

## 5. 新功能施工顺序
1. `client` 定接口契约（`ServiceI` / `Cmd` / `Qry` / `CO` / `Event`）
2. `domain` 建充血模型、`Gateway` 接口，并补纯内存单测
3. `infrastructure` 写 `DO` / `Mapper` / RPC Client / `Convertor` / `GatewayImpl`
4. `app` 写 `CmdExe` / `QryExe` / `EventHandler`，在 `ServiceImpl` 仅做一行转发
5. `adapter` 接薄入口（Controller / MQ Consumer / JobHandler）

## 6. 交付前强制自查
- [ ] 是否先对照了同层标杆类的包路径、注解与命名？
- [ ] `domain` 是否保持纯净（无 Web / ORM / Redis / RPC Client / `XxxTemplate` 依赖）？
- [ ] `client` 是否保持纯净（未引用 `domain` 实体或 `infrastructure` 的 `DO`）？
- [ ] 核心业务规则是否收敛在 `domain`，而非堆在 `Controller` / `ServiceImpl` / `CmdExe`？
- [ ] 写操作是否走 `Gateway` 接口，且仅纯查询使用 CQRS 读直通？
- [ ] 外部接入注解（`@PostMapping` / `@RocketMQMessageListener` / `@XxlJob`）是否全部留在 `adapter`？
- [ ] 改动是否已通过相关编译与单元测试？
```
