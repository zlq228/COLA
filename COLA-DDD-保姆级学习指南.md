# 🥤 Alibaba COLA v5 保姆级 DDD 实战学习指南

> **专为“习惯传统 MVC、在大型电商/微服务项目中看晕分层与 RPC 链路”的后端开发者定制**
>
> 本文档基于你本地仓库 `<COLA_REPO>` 的真实源码编写，所有模块名、类名、文件路径与调用链路均与当前仓库一一对应。

---

## 目录

1. [写在前面：为什么大厂代码不像 MVC？这份指南怎么用？](#1-写在前面为什么大厂代码不像-mvc这份指南怎么用)
2. [仓库全景地图：4 大目录分别是什么？](#2-仓库全景地图4-大目录分别是什么)
3. [环境准备与避坑指南（先让代码在本地跑起来）](#3-环境准备与避坑指南先让代码在本地跑起来)
4. [核心心法：30 分钟彻底吃透 COLA 五层架构与 4 大新手心魔](#4-核心心法30-分钟彻底吃透-cola-五层架构与-4-大新手心魔)
5. [源码保姆级精读（一）：`craftsman` — 经典多模块五层 + 模拟 RPC + CQRS](#5-源码保姆级精读一craftsman--经典多模块五层--模拟-rpc--cqrs)
6. [源码保姆级精读（二）：`charge` — COLA v5 轻量分层 + 复杂领域充血模型](#6-源码保姆级精读二charge--cola-v5-轻量分层--复杂领域充血模型)
7. [打通最后一公里：把 COLA 映射回你的“电商下单 + RPC + MQ + 定时任务”场景](#7-打通最后一公里把-cola-映射回你的电商下单--rpc--mq--定时任务场景)
8. [COLA 兵器谱：大厂高频通用组件速查](#8-cola-兵器谱大厂高频通用组件速查)
9. [macOS + IntelliJ IDEA 读 DDD / RPC 源码的 6 个保姆级神技](#9-macos--intellij-idea-读-ddd--rpc-源码的-6-个保姆级神技)
10. [7 天精读打卡路线图 & 3 个动手改造实战题](#10-7-天精读打卡路线图--3-个动手改造实战题)

---

## 1. 写在前面：为什么大厂代码不像 MVC？这份指南怎么用？

在学校或中小型项目里，我们最熟悉的是**传统三层 MVC（贫血模型）**：

```text
Controller  ──►  Service / ServiceImpl（几千行大杂烩，既调DB又调RPC又写if-else）  ──►  Mapper / DAO
```

但一进大厂（尤其是电商、交易、履约、计费这类复杂业务），你会发现代码变成了这样：
- 找不到熟悉的 `OrderServiceImpl` 一竿子捅到底，取而代之的是一堆 `adapter`、`client`、`app`、`domain`、`infrastructure`、`CmdExe`、`QryExe`、`Gateway`、`Convertor`、`CO`、`DO`……
- 很多类点进去只是个**接口**，不知道真正干活的代码藏在哪里；
- 业务逻辑里夹杂着大量**跨微服务的 RPC 调用（Dubbo / OpenFeign / HTTP）**，看链路看得头皮发麻。

**为什么大厂要折腾这么复杂？**
因为当业务膨胀到几十个团队、几百张表、几十个微服务协作时，传统 MVC 的 `Service` 会迅速腐烂成“上帝类”——**业务规则、数据库表结构、外部 RPC 接口全部死死耦合在一起**，改一行代码崩三个业务。

**COLA（Clean Object-Oriented and Layered Architecture，整洁面向对象分层架构）** 就是阿里把 **DDD（领域驱动设计）+ 六边形架构 + 整洁架构** 沉淀下来的“落地标准模板”。它的核心目标只有一句话：

> **把“易变的外部技术细节（HTTP、RPC、MySQL、Redis、MQ）”挡在最外层，把“核心业务规则”保护在最内层的 Domain 里，让业务代码像讲人话一样清晰、好测、好改。**

**学习这份指南的正确姿势**：
- **不要**一上来背 DDD 理论名词（聚合根、限界上下文、值对象……干背必劝退）；
- **直接跟着本指南的第 4、5、6 章**，在 IDEA 里顺着**真实的一条业务请求**，一个类一个类地点过去，看清楚每层到底干了什么活；
- 最后用第 7 章把学到的套路直接套回**电商下单链路**，你会立刻有“原来实习时看到的那些代码是这个意思”的顿悟感。

---

## 2. 仓库全景地图：4 大目录分别是什么？

打开 `<COLA_REPO>`，你会看到 3 个最核心的文件夹：

```text
COLA/
├── cola-archetypes/          # 【脚手架模板】用来通过 Maven 命令一键生成新项目的骨架
│   ├── cola-archetype-web/      # 标准多模块 Web 应用（含 adapter/app/client/domain/infrastructure/start）
│   ├── cola-archetype-service/  # 标准多模块纯后端服务（无 web adapter，适合纯 Dubbo/RPC 服务）
│   └── cola-archetype-light/    # COLA v5 新增！单模块、靠 package 轻量级分层（内容即 charge 模板）
│
├── cola-components/          # 【通用组件库】大厂常用“兵器”，可单独引入任意 Spring Boot 项目
│   ├── cola-component-dto/                 # 统一出参/入参：Response、SingleResponse、MultiResponse、Command、Query
│   ├── cola-component-exception/           # 统一异常：BizException（业务异常）、SysException（系统异常）、Assert
│   ├── cola-component-catchlog-starter/    # @CatchAndLog 注解：自动记录入参出参日志 + 统一异常捕获
│   ├── cola-component-domain-starter/      # @Entity + DomainFactory：让领域实体支持 Spring 依赖注入
│   ├── cola-component-statemachine/        # 轻量级无状态状态机（极适合电商订单状态流转！）
│   ├── cola-component-extension-starter/   # 扩展点机制（用 @Extension + BizScenario 消灭业务线 if-else）
│   ├── cola-component-ruleengine/          # 轻量级规则引擎
│   ├── cola-component-job/                 # 任务相关组件
│   ├── cola-component-test-container/      # 交互式单测容器
│   └── cola-component-unittest/            # COLA v5 单元测试辅助组件
│
└── cola-samples/             # 【★ 最核心学习区：两个官方实战案例 ★】
    ├── craftsman/            # 案例 1：阿里工匠/技术影响力评分系统（标准多 Maven 模块五层架构 + 模拟 RPC + CQRS）
    └── charge/               # 案例 2：运营商套餐计费系统（COLA v5 单模块轻量分包 + 教科书级充血模型与策略组合）
```

> **推荐学习顺序**：先看懂 `craftsman` 的**多模块物理分层与 RPC 隔离** → 再看懂 `charge` 的**复杂业务领域建模与无 Spring 极速单测** → 最后按需看 `cola-components` 里的状态机与扩展点。

---

## 3. 环境准备与避坑指南（先让代码在本地跑起来）

### 3.1 本地环境要求
- **JDK**：17+（COLA v5 `cola-components` 和 `cola-samples/charge` 均基于 JDK 17 + Spring Boot 3.x；你当前本机已安装 OpenJDK 17.0.16 和 Maven 3.9.11，完全满足）。
- **IDE**：IntelliJ IDEA（推荐安装 **Lombok** 插件，否则 `@Data` / `@Slf4j` 会报红）。

### 3.2 新手打开仓库必踩的 3 个坑（提前帮你排雷！）

1. **坑 1：直接打开 `cola-samples/craftsman` 编译报错找不到 `5.x-SNAPSHOT` 依赖**
   - **原因**：`craftsman/pom.xml` 依赖了 `<cola.components.version>5.x-SNAPSHOT</cola.components.version>`，这是本地快照版，Maven 中央仓库里没有。
   - **解决**：先在仓库根目录把 `cola-components` 安装到本地 Maven 仓库：
     ```bash
     cd "<COLA_REPO>/cola-components"
     mvn clean install -DskipTests
     ```

2. **坑 2：`craftsman` 和 `charge` 的 Spring Boot / JDK 版本不一样**
   - `cola-samples/craftsman/pom.xml`：使用 Spring Boot `2.7.5` + `javax.*` 注解 + Maven 编译目标 `1.8`（JDK 17 可以直接编译运行，但注意它是独立子项目，**用 IDEA 单独打开或作为独立 Maven 项目加载更清爽**）。
   - `cola-samples/charge/pom.xml`：使用 Spring Boot `3.2.0` + `jakarta.*` 注解 + Java `17`。而且在根目录 `pom.xml` 中 `charge` 默认被注释掉了，需要**在 IDEA 中单独打开 `cola-samples/charge/pom.xml`**。

3. **坑 3：单独跑 `cola-samples/charge` 时可能报找不到 `cola-component-test-container:4.4.0-SNAPSHOT`**
   - **原因**：查看 `cola-samples/charge/pom.xml` 第 63–67 行，它写死了旧版快照 `4.4.0-SNAPSHOT`。
   - **解决**：如果本地构建 `charge` 报这个依赖拉不到，把 `cola-samples/charge/pom.xml` 里该依赖的版本号改成你刚本地安装好的 `5.x-SNAPSHOT`（或者改成 Maven 中央仓库已发布的正式版本如 `5.0.0`），然后刷新 Maven 即可。
   - **特别说明**：`charge` 里的核心领域单测（如 `ChargeRecordRuleTest.java`）**不依赖数据库、也不需要启动 Spring Boot**，在 IDEA 里点类旁边的绿色小三角就能直接跑通！

### 3.3 （进阶）用 COLA 脚手架一键生成自己的空项目
等你学完想自己练手写一个电商小项目时，在任意空目录执行（需要先确认 Maven 中央仓库或本地已有对应版本）：

```bash
# 生成标准多模块 Web 项目（adapter + app + client + domain + infrastructure + start）
mvn archetype:generate \
    -DgroupId=com.example.shop \
    -DartifactId=demo-shop \
    -Dversion=1.0.0-SNAPSHOT \
    -Dpackage=com.example.shop \
    -DarchetypeArtifactId=cola-framework-archetype-web \
    -DarchetypeGroupId=com.alibaba.cola \
    -DarchetypeVersion=5.0.0
```

---

## 4. 核心心法：30 分钟彻底吃透 COLA 五层架构与 4 大新手心魔

在看具体代码前，先把这 **1 张全景图 + 4 个核心问题** 刻进脑子里，之后你看任何 DDD 项目都不会再迷路。

### 4.1 COLA 五层架构与真实依赖方向

以 `cola-samples/craftsman` 的真实 Maven 模块（每个模块都有独立 `pom.xml`）为例：

```mermaid
flowchart TB
    Start["start（启动模块：SpringBootApplication + 配置文件）"]
    Adapter["adapter（适配层：HTTP Controller / RPC Provider / MQ 消费者 / 定时任务入口）"]
    App["app（应用层：ServiceImpl / CmdExe / QryExe / EventHandler，负责编排流程）"]
    Client["client（契约层：ServiceI 接口 / Cmd / Qry / CO / DomainEvent，极其干净，打包给外部调 RPC）"]
    Infra["infrastructure（基础设施层：GatewayImpl / DB Mapper / RPC Client / Convertor / DO / MQ发送）"]
    Domain["domain（核心领域层：Entity 充血实体 / ValueObject / DomainService / Gateway 抽象接口）"]

    Start --> Adapter
    Adapter --> App
    App --> Client
    App --> Infra
    App -.->|通过接口调用| Domain
    Infra --> Domain
    Infra --> Client
```

> **核心铁律（背下来！）**：
> 1. **`domain` 是国王，它谁都不认识！** 打开 `craftsman-domain/pom.xml` 你会发现：它**没有** `spring-boot-starter-web`，**没有** `mybatis`，**没有** `mysql`。它只关心纯业务规则。
> 2. **`client` 是名片，专门给外部微服务用！** 当别的服务（比如“订单服务”）要通过 Dubbo / OpenFeign 调用你时，只需要引入你的 `xxx-client` jar 包，拿到里面的 `xxxServiceI` 接口和 `Cmd/Qry/CO` 对象即可，完全看不到你的内部实现。
> 3. **所有“脏活累活”（连数据库、连 Redis、调别人的 RPC、发 MQ）统统扔进 `infrastructure`！**

---

### 4.2 破解新手最容易懵的 4 大心魔

#### 心魔 1：为什么那么多对象（`Cmd` / `Qry` / `CO` / `Entity` / `DO`），不能一个类用到底吗？

传统 MVC 喜欢一个 `Order` 实体类既当数据库表映射、又当接口入参、又当返回值。一旦数据库加字段或前端要改结构，牵一发而动全身。COLA 把对象按**“站在哪一层”**严格区分：

| 对象后缀 | 全称 / 含义 | 所在层 | 职责（人话版） | 在本仓库里的真实例子 |
| :--- | :--- | :--- | :--- | :--- |
| **`Cmd`** | Command（写命令） | `client` | **写操作**入参（增/删/改/触发动作） | `ATAMetricAddCmd`、`RefreshScoreCmd` |
| **`Qry`** | Query（查请求） | `client` | **读操作**入参（查询条件/分页） | `ATAMetricQry`、`UserProfileListQry` |
| **`CO`** / **`DTO`** | Client Object（客户端对象） | `client` | **返回给外部/前端**的数据视图 | `ATAMetricCO`、`ChargeRecordDto` |
| **`Entity`** / **领域对象** | 领域实体 / 值对象 | `domain` | **带着业务方法**的充血模型（核心！） | `UserProfile`、`Account`、`Money` |
| **`DO`** | Data Object（数据对象） | `infrastructure` | 与**数据库表字段**或**外部 RPC 报文**一一映射 | `MetricDO`、`BugMetricDO`（RPC用） |
| **`Convertor`** | 转换器 | `infrastructure` / `app` | 负责 `DO ↔ Entity ↔ CO` 互转 | `MetricConvertor`、`UserProfileConvertor` |

> **读码速记**：看到 `DO` 就知道在碰数据库/RPC；看到 `Cmd/Qry/CO` 就知道是接口进出参；看到没有后缀的纯业务名词（`Account`、`Session`、`UserProfile`）就知道进了核心 `domain` 层！

---

#### 心魔 2：什么是“依赖倒置（DIP）”？为什么我点 `Gateway` 跳过去只有接口？

这是你实习时觉得“类与类调用链路断掉”的头号元凶！

- **传统 MVC**：`Service` 直接 `@Autowired` 注入 `UserMapper`（高层业务依赖底层数据库实现）。
- **COLA / DDD**：
  1. **`domain` 层先立规矩**：在 `domain/gateway/` 下定义一个接口，比如 `AccountGateway`（“我不管账户数据存在 MySQL、Redis 还是在隔壁微服务，反正你给我提供一个 `getAccount(phoneNo)` 方法就行！”）。
  2. **`infrastructure` 层去干脏活**：在 `infrastructure` 里写一个 `AccountGatewayImpl implements AccountGateway`，内部用 `RestClient` / Dubbo / Feign / MyBatis 去把数据拿回来，并翻译成 `Account` 领域对象。
  3. **Spring 运行时自动装配**：`app` 或 `domain` 里注入 `AccountGateway`，运行时 Spring 自动把 `AccountGatewayImpl` 塞进去。

**一句话总结**：**接口定义在 `domain/gateway`，实现藏在 `infrastructure/gatewayimpl`**。读代码时遇到 `xxxGateway`，直接找它的实现类 `xxxGatewayImpl` 就能接上链路！

---

#### 心魔 3：跨微服务 RPC 调用（Dubbo / Feign / HTTP）应该放哪？

你在电商实习时，肯定见过大量“A 服务调 B 服务、B 服务调 C 服务”的代码。在 COLA 中，跨服务 RPC 有明确的两个位置：

1. **别人调我（RPC 服务端 / Provider）** → 放在 **`adapter`**（或直接把 `app` 层的 `XxxServiceImpl` 加上 `@DubboService` 暴露 `client` 层的 `XxxServiceI` 接口）。
   - 记住：`adapter` 是所有**外部流量入口**的统称——HTTP `Controller`、Dubbo/gRPC 入口、RocketMQ 消费者 `Consumer`、XXL-JOB 定时任务 `JobHandler`，本质都是“触发我们系统的入口”，全部属于 `adapter` 层！
2. **我调别人（RPC 客户端 / Consumer）** → 放在 **`infrastructure` 的 `GatewayImpl` 里（防腐层 ACL）**！
   - 真实案例 1：`cola-samples/craftsman/.../gatewayimpl/rpc/BugMetricMapper.java`（明确注释模拟跨系统 RPC 调用，被 `MetricGatewayImpl` 封装，转换成 `domain` 层的 `BugMetric`）。
   - 真实案例 2：`cola-samples/charge/.../infrastructure/AccountGatewayImpl.java`（内部用 Spring `RestClient` 发起 HTTP 远程调用 `/v1/api/account/{account}` 获取外部账户系统数据）。
   - **好处**：哪怕隔壁“商品服务”某天把接口字段全改了，或者从 HTTP 换成了 Dubbo，你的 `domain` 业务代码**一行都不用改**，只需要改 `infrastructure` 里的 `GatewayImpl` 翻译逻辑！

---

#### 心魔 4：CQRS 读写分离——为什么有的直接调 `Mapper`，有的绕一圈走 `Domain`？

你在看 `craftsman-app` 时一定会注意到这个神奇现象：
- **写操作（Command）**：`ATAMetricAddCmdExe`、`RefreshScoreCmdExe` → 乖乖走 `Domain` 充血模型 + `Gateway`（因为写操作必须校验业务规则、保护数据一致性、发领域事件）。
- **读操作（Query）**：`ATAMetricQryExe` → **直接注入 `MetricMapper` 查数据库，拼装成 `ATAMetricCO` 返回，压根没经过 `Domain` 层！**

**为什么？** 读列表/搜索/导出报表往往涉及多表 join、分页、大宽表展示，硬塞进 `Domain` 实体只会把代码写得又慢又臃肿。**写走领域模型保正确性，读走直连查询保性能和简洁**——这就是大厂最实用的轻量级 CQRS！

---

## 5. 源码保姆级精读（一）：`craftsman` — 经典多模块五层 + 模拟 RPC + CQRS

**业务背景**：`cola-samples/craftsman` 是阿里内部的“工程师技术影响力/工匠评分系统”。员工录入自己写的 ATA 技术文章、专利、论文、代码重构、技术分享等指标，系统结合外部系统的代码 Bug 率、应用质量等数据，按角色权重计算该员工的综合技术得分。

### 5.1 先看 `craftsman` 的 6 个 Maven 子模块

| 模块名 | 职责 | 重点先看哪几个文件 |
| :--- | :--- | :--- |
| `craftsman-client` | 接口契约 + 入参出参 + 领域事件 | `api/MetricsServiceI.java`、`dto/ATAMetricAddCmd.java`、`dto/RefreshScoreCmd.java` |
| `craftsman-adapter` | 入口适配层（Web Controller） | `web/MetricsController.java` |
| `craftsman-app` | 应用编排层（外观 Service + Cmd/Qry 执行器 + 事件处理） | `service/MetricsServiceImpl.java`、`command/ATAMetricAddCmdExe.java`、`command/RefreshScoreCmdExe.java`、`command/query/ATAMetricQryExe.java`、`event/handler/MetricItemCreatedHandler.java` |
| `craftsman-domain` | 纯业务领域层（充血实体 + 指标计算规则 + Gateway 接口） | `domain/user/UserProfile.java`、`domain/gateway/MetricGateway.java`、`domain/metrics/techinfluence/ATAMetric.java` |
| `craftsman-infrastructure` | 基础设施层（Gateway 实现 + MyBatis Mapper + 模拟 RPC + 转换器 + DO） | `gatewayimpl/MetricGatewayImpl.java`、`gatewayimpl/rpc/BugMetricMapper.java`、`convertor/MetricConvertor.java` |
| `start` | Spring Boot 启动入口与集成测试 | `Application.java` |

---

### 5.2 链路一：写操作全链路（新增一条 ATA 文章指标）

在 IDEA 里依次点开下面 **8 个文件**，跟着这条线走一遍，你就彻底明白一次 POST 请求是怎么穿过 5 层的：

```mermaid
sequenceDiagram
    autonumber
    participant Client as 前端 / 外部调用方
    participant Ctrl as MetricsController<br/>(adapter层)
    participant Svc as MetricsServiceImpl<br/>(app层 外观)
    participant Exe as ATAMetricAddCmdExe<br/>(app层 执行器)
    participant Domain as ATAMetricItem / UserProfile<br/>(domain层)
    participant Gw as MetricGatewayImpl<br/>(infrastructure层)
    participant DB as MetricMapper<br/>(数据库)
    participant Evt as DomainEventPublisher<br/>(领域事件)

    Client->>Ctrl: POST /metrics/ata (ATAMetricAddCmd)
    Ctrl->>Svc: metricsService.addATAMetric(cmd)
    Note over Svc: @CatchAndLog 自动打日志+统一异常包装<br/>本身不写业务，只做路由分发
    Svc->>Exe: ataMetricAddCmdExe.execute(cmd)
    Exe->>Domain: 组装领域对象 ATAMetricItem + 挂载上级树
    Exe->>Gw: metricGateway.save(ataMetricItem)
    Note over Exe,Gw: Exe 只依赖 domain 的 MetricGateway 接口!
    Gw->>Gw: MetricConvertor.toDataObject(metricItem) 转成 MetricDO
    Gw->>DB: metricMapper.create(metricDO) 落库
    Gw->>Evt: domainEventPublisher.publish(MetricItemCreatedEvent)
    Evt-->>Client: （生产环境发MQ，由 MetricItemCreatedHandler 异步触发重算分数）
```

**关键源码细节对照（打开对应文件核对）**：
1. **`adapter` 极薄**：打开 `craftsman-adapter/.../web/MetricsController.java`（仅 29 行），它只做了一件事：接 HTTP 参数，直接转发给 `MetricsServiceI`（定义在 `client` 层）。
2. **为什么 `MetricsServiceImpl` 里全是一行行转发给 `xxxExe.execute(cmd)`？**
   - 打开 `craftsman-app/.../service/MetricsServiceImpl.java`：传统 MVC 会把 9 个方法全堆在 `MetricsServiceImpl` 里，很快膨胀到 2000 行。
   - COLA 采用 **Command 模式（单一职责）**：`MetricsServiceImpl` 只当“前台接待员”（顺便挂一个 `@CatchAndLog` 统一接异常打日志），每个业务用例拆成独立的 `ATAMetricAddCmdExe`、`MetricDeleteCmdExe`、`RefreshScoreCmdExe`，一个文件只干一件事，团队 10 个人改同一个模块也不会 Git 冲突！
3. **防腐与落库**：打开 `craftsman-infrastructure/.../gatewayimpl/MetricGatewayImpl.java` 的 `save()` 方法：
   - 第 56 行：`MetricConvertor.toDataObject(metricItem)` 把**领域对象**转成**数据库表对象 `MetricDO`**；
   - 第 58 行：调 MyBatis `metricMapper.create(metricDO)` 落库；
   - 第 61–65 行：构造并发布领域事件 `MetricItemCreatedEvent`（看 `DomainEventPublisher.java` 注释写得很直白：`Normally DomainEvent should be sent to Messaging Middleware`，也就是生产环境这里直接换成发 **RocketMQ / Kafka**！消费端就是 `craftsman-app/.../event/handler/MetricItemCreatedHandler.java`，收到消息后自动调用 `userProfileService.refreshScore(cmd)` 异步刷新分数）。

---

### 5.3 链路二：跨服务 RPC + 充血模型自计算（刷新员工总分）

这是**最接近你实习痛点**的一条链路！打开 `craftsman-app/.../command/RefreshScoreCmdExe.java`（仅 78 行，像读白话文一样舒服）：

```java
// RefreshScoreCmdExe.java 核心主干
public Response execute(RefreshScoreCmd cmd) {
    UserProfile userProfile = getUserProfile(cmd); // 1. 查用户档案
    calculateScore(userProfile);                   // 2. 加载各维度指标并计算总分
    update(userProfile);                           // 3. 落库更新
    return Response.buildSuccess();
}
```

现在重点追踪第 2 步 `calculateScore(userProfile)` 中的 `loadDevQualityMetrics`：

```mermaid
flowchart LR
    A["RefreshScoreCmdExe<br/>(app层)"] -->|"调接口 metricGateway.getBugMetric(userId)"| B["MetricGateway 接口<br/>(domain层)"]
    B -.->|"Spring注入实现"| C["MetricGatewayImpl<br/>(infrastructure层)"]
    C -->|"调外部系统 RPC"| D["rpc/BugMetricMapper<br/>(模拟 Dubbo/Feign)"]
    D -->|"返回外部报文 BugMetricDO"| C
    C -->|"防腐层翻译成领域对象 BugMetric"| A
    A -->|"挂载完毕后调 userProfile.calculateScore()"| E["UserProfile 充血实体<br/>(domain层自己算加权总分!)"]
```

**看懂这 3 个精髓，你就超越了 80% 的初学者**：
1. **`RefreshScoreCmdExe`（App 层）只当“包工头/导演”**：它只负责去各个 Gateway 把演员（`UserProfile`、`InfluenceMetric`、`BugMetric`、`AppMetric`）请到场并组装好，最后喊一声 `userProfile.calculateScore()`！
2. **远程 RPC 完全被 `MetricGatewayImpl` 藏起来了**：打开 `craftsman-infrastructure/.../gatewayimpl/rpc/BugMetricMapper.java`，作者注释写着：*“模拟一个 RPC 的 Tunnel，假设 Bug 数和代码 checkin 数在另外一个系统中，需要通过 RPC 调用才能获取”*。在 `MetricGatewayImpl.getBugMetric()` 里，先把 RPC 返回的 `BugMetricDO` 翻译成 `domain` 层的 `BugMetricItem` 和 `BugMetric` 再交上去——**上层根本不需要知道这个数据是从 MySQL 查的还是调 Dubbo 拿的！**
3. **充血模型的威力**：打开 `craftsman-domain/.../domain/user/UserProfile.java` 第 46–88 行。算分逻辑（四维分数计算、边界截断 `0~100`、按角色权重加权求和）全写在 `UserProfile` 和各个 `Metric` 领域对象自己的方法里，**不再散落在 `ServiceImpl` 里！**

---

### 5.4 链路三：读操作直通车（CQRS 查询列表）

打开 `craftsman-app/.../command/query/ATAMetricQryExe.java`（仅 33 行）：
- 注意它注入的不是 `MetricGateway`，而是直接 `@Resource private MetricMapper metricMapper;`！
- 查出 `List<MetricDO>` 后直接解析 JSON 转成 `List<ATAMetricCO>` 返回 `MultiResponse.of(ataMetricCOList)`。
- **记住这个经验**：不要教条主义！**写操作走 Domain 保业务纯洁，纯查询走 Mapper 保开发效率与性能**。

---

## 6. 源码保姆级精读（二）：`charge` — COLA v5 轻量分层 + 复杂领域充血模型

很多开发者看完多模块的 `craftsman` 后会吐槽：“一个简单服务建 6 个 Maven 子模块，来回切目录好累啊！”
所以在 **COLA v5** 中，作者专门推出了 **`cola-archetype-light`** 和 **`cola-samples/charge`**：**单 Maven 模块，改用顶层 package（`adapter` / `application` / `domain` / `infrastructure`）做逻辑分层**，同时把全部火力集中在展示 **DDD 最值钱的地方——如何用领域模型优雅解决复杂业务规则！**

### 6.1 业务需求：运营商通话叠加计费（像极了电商优惠券叠加算价！）

读一下 `cola-samples/charge/README.md`，需求非常真实：
一次通话过程中，通话控制系统会周期性多次调用计费系统，一个用户可能**同时拥有多种套餐**，计费有严格优先级：
1. **家庭套餐（优先级最高）**：月费 20 元，和亲情号主叫/被叫全部免费（0 元）；
2. **固定时长套餐（优先级次之）**：月费 100 元，包含 200 分钟主叫 + 200 分钟被叫免费，用完后剩余时长进入下一层套餐计费；
3. **基础套餐（兜底）**：主叫 0.5 元/分钟，被叫 0.4 元/分钟。

> **换位思考**：如果用传统 MVC 写这个需求，你是不是要在 `ChargeServiceImpl` 里写一个 300 行的巨型 `if-else`：先查有没有亲情号、再扣免费分钟数、如果扣不完再算超出部分、主叫乘 0.5 被叫乘 0.4、然后调账户系统扣款……过两天产品说“加个夜间半价套餐”，整个方法直接炸裂！

### 6.2 看 COLA `charge` 怎么用 DDD 拆解得干干净净

先看包结构（就在 `cola-samples/charge/src/main/java/com/huawei/charging/` 下）：
- `adapter/`：`ChargeController`（提供 `begin`、`charge`、`end`、`getChargeRecord` 4 个接口）
- `application/`：`ChargeServiceI`、`ChargeServiceImpl`、`dto/`
- `domain/`：
  - `account/`：`Account`（账户充血实体）、`AccountDomainService`（跨两个账户校验余额的领域服务）
  - `charge/`：`Session`、`ChargeContext`（计费上下文）、`ChargeRecord`、`Money`（**值对象**，封装金额运算，杜绝裸用 `double`/`BigDecimal` 到处算错！）
  - `charge/chargeplan/`：套餐模型（`BasicChargePlan`、`FixedTimeChangePlan`、`FamilyChargePlan`）
  - `charge/chargerule/`：计费规则（`ChargeRuleFactory`、`CompositeChargeRule` + 3 个独立规则类）
  - `gateway/`：`AccountGateway`、`SessionGateway`、`ChargeGateway`
- `infrastructure/`：`AccountGatewayImpl`（用 `RestClient` 调外部账户系统）、`SessionGatewayImpl`、`RestClientBean`

### 6.3 逐行追踪核心计费调用链路（`POST /session/{sessionId}/charge`）

```mermaid
sequenceDiagram
    autonumber
    participant Sys as 通话控制系统
    participant Ctrl as ChargeController<br/>(adapter)
    participant App as ChargeServiceImpl<br/>(application)
    participant SGw as SessionGatewayImpl<br/>(infrastructure)
    participant AGw as AccountGatewayImpl<br/>(infrastructure · RPC/HTTP)
    participant Acc as Account 充血实体<br/>(domain)
    participant Rule as CompositeChargeRule<br/>(domain · 组合规则链)
    participant CGw as ChargeGateway<br/>(domain接口 / JPA实现)

    Sys->>Ctrl: POST /session/{id}/charge?duration=10
    Ctrl->>App: chargeService.charge(ChargeRequest)
    App->>SGw: sessionGateway.get(sessionId) 获取本次通话会话
    Note over App: 计算增量时长: durationToCharge = 总时长 - 已计费时长
    App->>AGw: accountGateway.getAccount(主叫号码)
    Note over AGw: 通过 RestClient 远程请求外部账户服务<br/>GET /v1/api/account/{account}
    App->>Acc: callingAccount.charge(callingCtx)
    Acc->>Rule: ChargeRuleFactory.get(chargePlanList) 按优先级组装规则链
    loop 按套餐优先级依次抵扣 remaining durationToCharge
        Rule->>Rule: 1. FamilyChargeRule（亲情号？直接清零时长）
        Rule->>Rule: 2. FixedTimeChargeRule（扣免费分钟数，剩余传给下一条）
        Rule->>Rule: 3. BasicChargeRule（按 0.5/0.4 扣余额 Money）
    end
    Acc->>AGw: accountGateway.sync(phoneNo, chargeRecords) 同步扣费到账户系统
    Note over App: 同样流程对被叫方执行 chargeCalled(...)
    App->>CGw: chargeGateway.saveAll(chargeRecordList) 持久化计费流水
    App->>App: session.setChargedDuration(request.getDuration())
```

### 6.4 `charge` 项目里最值得反复咀嚼的 4 个 DDD 黄金设计

1. **什么时候用 `Entity` 方法，什么时候用 `DomainService`？**
   - 看 `Account.java` 第 68 行：`callingAccount.checkRemaining()`（检查**单个**账户余额够不够，属于 `Account` 自己的事，直接写在实体里）。
   - 看 `AccountDomainService.java` 第 15 行：`canSessionStart(Session session)`（判断通话能否发起，需要同时查**主叫账户 + 被叫账户**两个实体，不属于单个账户的职责，于是提升到 `AccountDomainService` 协调！）。
   - **判断口诀**：单实体内部行为放 `Entity`，跨多个实体协作的纯业务逻辑放 `DomainService`，串联流程+调外部持久化/事务控制放 `ApplicationService`。

2. **值对象（Value Object）的教科书示例：`Money.java`**
   - 打开 `domain/charge/Money.java`：金额被封装成独立的 `Money` 对象，自带 `isLessThan()`、加减乘除和精度/单位处理，彻底避免业务代码里满屏 `BigDecimal.compareTo(...) < 0` 的晦涩写法。

3. **组合模式 + 工厂模式消灭 `if-else`：`ChargeRuleFactory` + `CompositeChargeRule`**
   - 每个套餐只管自己的规则（打开 `FamilyChargeRule.java`，只有 27 行！），算完后把 `ctx.setDurationToCharge(剩余未抵扣时长)` 往下传。
   - 以后新增“VIP 折扣套餐”，**完全不用改老套餐代码**，只需新增一个 `VipChargePlan` 和 `VipChargeRule`，符合开闭原则！

4. **DDD 带来的终极爽点：0.1 秒无框架单测 + 架构守护测试**
   - 打开 `src/test/java/com/huawei/charging/domain/ChargeRecordRuleTest.java`：你不用起 Tomcat、不用连 MySQL、不用 Mock 一堆 Spring Bean，直接 `new Account(...)`、`new BasicChargeRule().doCharge(ctx)`，**毫秒级验证最核心的算费逻辑**！
   - 打开 `src/test/java/com/huawei/charging/CleanArchTest.java`：虽然代码目前被注释着，但它展示了大厂防止单模块包分层腐烂的利器——**ArchUnit**（用代码写单元测试，强制校验 `adapter` 不能被内层反向引用、`domain` 不能依赖 `infrastructure`，谁敢违规写代码 CI 直接报错！）。

---

## 7. 打通最后一公里：把 COLA 映射回你的“电商下单 + RPC + MQ + 定时任务”场景

为了彻底解决你实习时“看不懂电商大项目”的困惑，我们现在把一个**典型大厂电商“创建订单”业务**（涉及 **Nacos + Dubbo/OpenFeign + RocketMQ + XXL-JOB + MySQL + Redis**）直接放进 COLA 五层里，看看每一行代码究竟该躺在哪里：

```mermaid
flowchart TB
    subgraph 外部触发入口["1. 入口层 (order-adapter)"]
        A1["OrderController<br/>用户点击提交订单 HTTP"]
        A2["OrderDubboProvider<br/>其他服务 RPC 调我"]
        A3["PaySuccessMqConsumer<br/>RocketMQ 监听支付成功消息"]
        A4["OrderTimeoutXxlJob<br/>XXL-JOB 兜底扫超时未付订单"]
    end

    subgraph 契约层["2. 契约层 (order-client)"]
        C1["OrderServiceI 接口"]
        C2["OrderCreateCmd / OrderDetailQry / OrderCO"]
        C3["OrderCreatedEvent 领域事件"]
    end

    subgraph 应用编排层["3. 应用层 (order-app)"]
        B1["OrderServiceImpl<br/>(@Service + @CatchAndLog 外观分发)"]
        B2["OrderCreateCmdExe<br/>编排：查商品→算价→锁库存→落订单→发延迟关单MQ"]
        B3["OrderDetailQryExe<br/>CQRS 读直通：直接查 OrderMapper 返回 OrderCO"]
    end

    subgraph 核心领域层["4. 核心领域层 (order-domain)"]
        D1["Order 聚合根 / OrderItem / Money<br/>order.calculatePayAmount() / order.cancel()"]
        D2["PriceDomainService / 优惠叠加规则<br/>(参考 charge 的 CompositeChargeRule!)"]
        D3["OrderGateway / InventoryGateway / ProductGateway / CouponGateway<br/>(纯接口！不关心底下是DB还是RPC!)"]
    end

    subgraph 基础设施层["5. 基础设施层 (order-infrastructure)"]
        E1["OrderGatewayImpl → OrderMapper (MySQL/ShardingSphere) + Redis"]
        E2["InventoryGatewayImpl → @DubboReference / @FeignClient 调库存服务 RPC"]
        E3["ProductGatewayImpl → @DubboReference / @FeignClient 调商品服务 RPC"]
        E4["OrderEventPublisherImpl → RocketMQTemplate 发延迟关单消息"]
    end

    A1 & A2 & A3 & A4 --> B1
    B1 --> B2 & B3
    B2 --> D1 & D2 & D3
    B3 -.->|读直通| E1
    E1 & E2 & E3 & E4 -->|implements 依赖倒置| D3
```

**对照这张图回想你实习时见过的电商代码，是不是一下子全通了？**
- 以前你觉得“这代码怎么没有 Controller？” → 因为它可能是纯微服务（用 `cola-archetype-service` 生成的），入口在 `adapter` 里的 **RPC Provider**、**MQ Consumer** 或 **XXL-JOB Handler**！
- 以前你觉得“为什么调个商品/库存接口要绕两三层？” → 因为 `app/domain` 调的是 `ProductGateway`（领域接口），真正的 `@FeignClient` / `@DubboReference` 藏在 `infrastructure` 的 `ProductGatewayImpl` 里（做 RPC 报文到领域对象的防腐翻译，以及异常/降级兜底）！
- 以前你觉得“Nacos 在哪里起作用？” → Nacos 属于**基础设施配置与服务注册中心**，它的配置放在 `start` 模块的 `application.yml` / `bootstrap.yml` 里，默默支撑着 `adapter` 暴露服务和 `infrastructure` 发现下游 RPC 服务，**`domain` 层压根感知不到 Nacos 的存在**！

---

## 8. COLA 兵器谱：大厂高频通用组件速查

在 `cola-components/` 目录下，有 5 个组件在真实企业项目（哪怕不是纯 DDD 项目）中也极其好用，建议直接打开它们的 `src/test` 单测看用法：

| 组件名 | 核心解决什么痛点 | 必看入口源码 / 测试类 | 电商实战使用场景 |
| :--- | :--- | :--- | :--- |
| **`cola-component-dto`** | 统一接口入参出参规范，告别各种自定义 `Result<T>` | `cola-components/cola-component-dto` | 所有微服务接口统一返回 `Response` / `SingleResponse<T>` / `MultiResponse<T>` / `PageResponse<T>` |
| **`cola-component-exception`** | 区分“用户/业务可预期异常”和“系统故障异常” | `BizException`、`SysException`、`Assert` | 库存不足抛 `BizException`（不触发告警）；数据库断连抛 `SysException`（触发告警） |
| **`cola-component-catchlog-starter`** | 告别每个接口手写 `try-catch` 和打入参/出参/耗时日志 | `@CatchAndLog` 注解 | 加在 `app` 层 `XxxServiceImpl` 上，自动统一日志与异常转 `Response` |
| **`cola-component-statemachine`** | **神器！** 消灭订单/售后状态流转的一堆 `if (status == PAID)` | `cola-components/cola-component-statemachine/src/test` | 电商订单状态机（待支付 → 已支付 → 已发货 → 已完成 / 已取消），无状态、线程安全、支持导出 PlantUML 状态图 |
| **`cola-component-extension-starter`** | **大厂杀手锏！** 解决多业务线/多渠道逻辑差异（如天猫 vs 淘宝 vs 1688 下单校验不同） | `cola-components/cola-component-extension-starter/src/test/.../ExtensionTest.java` | 定义 `OrderCheckExtPt` 扩展点，不同业务方用 `@Extension(bizId="tmall", useCase="order")` 各自实现，通过 `BizScenario` 自动路由 |

---

## 9. macOS + IntelliJ IDEA 读 DDD / RPC 源码的 6 个保姆级神技

很多时候看不懂 DDD 代码，是因为**还在用“鼠标滚轮翻目录 + `⌘+点击` 进接口就卡住”的笨办法**。学会这 6 招（macOS 快捷键），看百万行大项目效率翻 5 倍：

1. **专治依赖倒置“跳到接口看不到实现”：`⌘ + ⌥ + B`（Go to Implementation）**
   - 当你在 `RefreshScoreCmdExe` 看到 `metricGateway.getBugMetric(...)` 时，**别按 `⌘ + B`**（那只会跳进 `MetricGateway` 接口），直接按 **`⌘ + ⌥ + B`**，瞬间直达 `MetricGatewayImpl.getBugMetric()`！
2. **专治“这方法到底是谁调的 / 它里面又调了谁”：`⌃ + ⌥ + H`（Call Hierarchy）**
   - 光标放到任意方法上按 `⌃ + ⌥ + H`，右侧弹出完整的**向上调用者树（Caller）**和**向下调用链路树（Callee）**，一眼看穿跨 5 层的完整链路！
3. **跨微服务追踪 RPC 调用：`⌘ + ⇧ + F`（Find in Files）**
   - 在大型微服务仓库（如多模块商城）里，遇到 `@FeignClient` / `@DubboReference` 跳不过去时：
     - 如果是 Dubbo：直接选中接口全名（如 `InventoryServiceI`），按 `⌘ + ⇧ + F` 全局搜 `implements InventoryServiceI`，直接定位到目标微服务的 `Provider` 实现类。
     - 如果是 OpenFeign / HTTP：直接全局搜 URL 路径片段（如 `/v1/api/account`），直接定位到目标微服务的 `Controller`！
4. **随时返回上一跳：`⌘ + [`（后退）和 `⌘ + ]`（前进）**
   - 顺着链路连跳 7、8 个文件后，按 `⌘ + [` 一步步原路退回，再也不会跳丢。
5. **把“类之间的关系”直接画成图**：
   - 在 `domain` 包或某个核心类（如 `UserProfile` / `ChargeRule`）上右键 → **Diagrams → Show Diagram**，IDEA 自动生成 UML 类图，继承/组合关系一目了然。
6. **实在绕晕了，直接 Debug 跑单测看 Call Stack（调用栈）**：
   - 在 `MetricGatewayImpl` 或 `FamilyChargeRule` 里打一个断点，用 Debug 模式跑对应的单元测试（如 `ChargeRecordRuleTest`），看左下角 **Frames（调用栈）**——从下往上就是最真实、最精确的一条运行时调用链路！

---

## 10. 7 天精读打卡路线图 & 3 个动手改造实战题

### 🗓️ 7 天打卡计划（每天 1~1.5 小时）

| 天数 | 今日目标 | 必读文件 & 具体动作 | 检验标准（能回答出就算过关） |
| :--- | :--- | :--- | :--- |
| **Day 1** | 环境打通 + 建立全局观 | 1. 在 `cola-components` 执行 `mvn clean install -DskipTests`<br>2. 精读本指南第 1~4 章<br>3. 查看 `craftsman` 下 6 个子模块的 `pom.xml` 依赖关系 | 能凭记忆画出 COLA 五层的依赖箭头，并说出为什么 `domain` 不依赖 `infrastructure` |
| **Day 2** | 吃透 `craftsman` 写链路与 CQRS | 精读 `MetricsController` → `MetricsServiceImpl` → `ATAMetricAddCmdExe` → `MetricGatewayImpl` → `MetricConvertor`；对比 `ATAMetricQryExe` | 能讲清 `Cmd / Qry / CO / Entity / DO` 的区别，以及为什么 `QryExe` 可以直调 `Mapper` |
| **Day 3** | 吃透 `craftsman` RPC 防腐与充血模型 | 精读 `RefreshScoreCmdExe` → `MetricGatewayImpl.getBugMetric` → `rpc/BugMetricMapper` → `UserProfile.calculateScore()` | 能用白话解释：如果外部 Bug 系统改了返回字段，只需要改哪一层？ |
| **Day 4** | 吃透 `charge` 轻量分层与复杂建模 | 精读 `cola-samples/charge/README.md`、`ChargeController`、`ChargeServiceImpl`、`Account`、`AccountDomainService`、`Money` | 能说出 `Account.checkRemaining()` 和 `AccountDomainService.canSessionStart()` 为什么分开放 |
| **Day 5** | 吃透 `charge` 规则引擎与无 Spring 单测 | 精读 `ChargeRuleFactory`、`CompositeChargeRule`、3 个 `ChargeRule` 实现类；在 IDEA 跑通 `ChargeRecordRuleTest` | 成功运行单测，并画出一次通话经过 3 个套餐规则的 `durationToCharge` 变化过程 |
| **Day 6** | 掌握 COLA 高频组件 | 阅读 `cola-component-statemachine` 和 `cola-component-extension-starter` 的单元测试代码 | 能看懂如何用状态机定义状态流转，以及如何用 `BizScenario` 路由不同业务扩展点 |
| **Day 7** | 动手改造 + 向实战迁移 | 完成下方 **3 道动手实战题**（至少做完前 2 题），然后开始 clone `nageoffer/congomall` 或 `coze-dev/coze-studio` 用同样的方法追一条完整链路！ | 自己写出的新需求严格遵守 COLA 分层，不破坏 `domain` 的纯净性 |

---

### 🛠️ 3 个由浅入深的动手改造实战题（强烈建议亲手写代码！）

1. **实战题 1（入门，检验开闭原则）**：在 `cola-samples/charge` 中新增第 4 种套餐——**“VIP 折上折套餐（`VipChargePlan` + `VipChargeRule`）”**：
   - 需求：优先级排在家庭套餐之后、固定时长套餐之前；每月前 50 分钟按 0.2 元/分钟收费。
   - 体验一下：**只新增类、几乎不改旧规则类**，并仿照 `ChargeRecordRuleTest` 写出单元测试跑通！
2. **实战题 2（进阶，练习分层与防腐）**：在 `cola-samples/craftsman` 中新增一种工程师指标——**“开源项目贡献指标（`OpenSourceMetric`）”**：
   - 顺着五层亲自写一遍：`client` 加 `OpenSourceMetricAddCmd` 和 `OpenSourceMetricCO` → `adapter` 加接口 → `app` 加 `OpenSourceMetricAddCmdExe` → `domain` 加 `OpenSourceMetricItem` 计分逻辑 → `infrastructure` 落库转换。
3. **实战题 3（对接电商场景）**：用 `cola-component-statemachine` 写一个独立的单元测试，实现电商订单状态机：
   - 状态：`UNPAID`（待支付）、`PAID`（已支付）、`SHIPPED`（已发货）、`COMPLETED`（已完成）、`CANCELLED`（已取消）；
   - 事件：`PAY`、`SHIP`、`CONFIRM`、`TIMEOUT_CANCEL`；
   - 体验状态机如何优雅拦截非法流转（比如 `UNPAID` 状态直接触发 `SHIP` 发货事件被拒绝）。

---

> **下一步进阶建议**：当你用 5~7 天把 `alibaba/COLA` 里的两个案例彻底消化完，你的“DDD 分层眼镜”就戴上了。接下来再去打开带有 **Nacos + Dubbo/OpenFeign + RocketMQ + XXL-JOB** 的完整业务项目（如 `nageoffer/congomall`、`nageoffer/12306`），或者一线大厂 Go DDD + Agent 项目（`coze-dev/coze-studio`），你会发现满屏的模块和接口瞬间变得井然有序！
