<!--
====================================================================
【CSDN 发布辅助信息（复制正文时可跳过本注释块）】
- 推荐标题：【架构】基于Alibaba COLA的保姆级DDD架构学习指南
- 推荐标签（最多 5 个）：DDD、COLA、Java架构、设计模式、AI编程
- 建议专栏：后端架构学习笔记 / DDD 实战从零到一
- 建议摘要（≤ 256 字）：
  27届应届生离职打基础笔记：基于阿里开源的Alibaba COLA v5源码，梳理MVC与DDD的区别、常见大厂服务端语言与架构偏好、COLA与DDD的配合关系、仓库目录与官方架构/依赖图、六大模块（adapter/client/app/domain/infrastructure/start）的职责与边界、各层对象后缀（Cmd/Qry/CO/DTO/DO/VO）及Convertor归层方式，并附自制10关68题离线互动测试HTML，以及用Skill+AGENTS.md+ArchUnit配合AI编程遵循项目规范的实践。
- 发布前自查清单：
  1. 预览第 2 章官方图片链接，如触发防盗链请本地下载后重新上传 CSDN 图床；
  2. Mermaid 图表在 CSDN 网页端可直接渲染，为了移动端观感更稳，建议把关键流程图截图转存为 PNG；
  3. 替换第 5 章（HTML 互动测试）与第 6 章（project-style-guard Skill）里的 GitHub 链接占位符与截图占位符。
====================================================================
-->

# 【架构】基于Alibaba COLA的保姆级DDD架构学习指南

小编言：标题党一下，本人27届应届生一枚，只是实习时苦受从mvc转ddd的“害”。本人适合“五灵根”学习法，必须从基础打起，没学基础直接AI Coding感觉失去对代码的掌控力，看项目时完全痛苦，离职后有时间自己再慢慢学习打基础，遂深刻学习架构，同时也学习一些Go和Agent新技术（感兴趣可以看其他文章）

这篇文章完全保姆级视角，基于Alibaba COLA，一点点学习每层的能力和边界，欢迎大家多批评指教~

> **本文导读**
> - **适合读者**：熟悉传统 Spring MVC 三层（Controller - Service - Mapper），想系统看懂 DDD 多模块项目的同学；以及希望通过规范文档约束 AI 按项目架构写代码的开发者。
> - **前置基础**：了解基本的 Spring Boot、MyBatis 和 Maven 用法即可直接阅读。
> - **主要内容**：
>   1. `MVC`、`DDD`、`COLA` 的区别与适用场景，以及各互联网大厂常见偏好；
>   2. COLA v5 仓库目录结构、官方架构图与真实 Maven 模块依赖关系；
>   3. 六大模块（`adapter` / `client` / `app` / `domain` / `infrastructure` / `start`）的职责、边界、子包说明，以及结合 `craftsman` 源码和电商订单场景的拆解；
>   4. 常见对象后缀（`Cmd` / `Qry` / `CO` / `DTO` / `VO` / `DO`）与 `Convertor` 归层规律；
>   5. 配套的 10 关 68 题离线互动测试 HTML；
>   6. 用于梳理项目风格并沉淀到 `AGENTS.md` 的 `project-style-guard` Skill。

@[toc]

---

## 一、先搞懂背景：为什么大厂都爱从 MVC 转向 DDD / COLA？

在学校做课设、写博客或者维护中小型后台时，最常见的是传统三层架构（平时口头常称为 MVC）：

```text
Controller（接 HTTP 请求） ──► Service / ServiceImpl（写全部逻辑） ──► Mapper / DAO（读写数据库）
```

这种结构开发很快：新建 3 个类，一个 `Order` 类同时承担表字段映射、接口入参和返回值，几分钟就能写完一个接口。

到了大厂核心业务线（比如电商、交易、履约、支付、计费），打开仓库往往会看到另一套组织方式：
- 原本集中的 `OrderServiceImpl` 被拆散到了 `adapter`、`client`、`app`、`domain`、`infrastructure` 等多个模块里，文件名带着 `CmdExe`、`QryExe`、`Gateway`、`Convertor`、`CO`、`DO` 等后缀；
- 很多方法跳转进去看到的是接口声明，具体实现分散在另一个模块；
- 业务逻辑里伴随着跨微服务的 RPC 调用（Dubbo / OpenFeign）、MQ 异步消息和定时任务，刚接触时很容易追丢链路。

这些分层是为了应对业务规模扩大后的复杂度问题。

### 1.1 传统 MVC 与 DDD 架构的核心区别，以及大厂服务端偏好

#### 1）传统 MVC 与 DDD 的演进背景

当项目只有几个人、十几张表时，传统三层架构非常高效。随着业务迭代到几十个团队、上百张表、几十个微服务协作，传统三层里的 `ServiceImpl` 往往会逐渐膨胀成几千行的大类：

- **贫血模型**：`Order` 类主要存放字段和 `getter/setter`，业务规则（能否取消、优惠券如何抵扣、状态如何流转）分散在各个 `ServiceImpl` 的 `if-else` 分支里，复用和维护成本高。
- **表结构与业务紧耦合**：开发流程通常从建表开始，实体直接对应表字段。底层拆表、增删字段或上下游接口调整时，Mapper、Service 和 Controller 往往需要联动修改。
- **技术细节混在业务逻辑中**：算价逻辑旁边直接写着 SQL 查询、Redis 读写、RPC 调用和发 MQ。想要验证一条“满 200 减 30”的规则，通常需要启动 Spring 容器、连接测试库并 Mock 外部依赖。

**DDD（Domain-Driven Design，领域驱动设计）** 的思路是把核心业务模型放在架构中心，把数据库、HTTP、RPC、MQ 这些容易变动的技术实现放到外层，让业务规则和技术框架彼此独立演进。

下表对比了两种架构的主要特点：

| 对比维度 | 传统三层 MVC | DDD（领域驱动设计） |
| :--- | :--- | :--- |
| **设计起点** | 数据库驱动：先设计表结构，再围绕表编写 CRUD | 业务领域驱动：先梳理统一语言、业务概念与规则，再设计存储 |
| **模型形态** | 贫血模型：实体存放字段和 `get/set`，逻辑集中在 `ServiceImpl` | 充血模型：数据和对应的核心行为内聚在领域实体内部 |
| **依赖方向** | 自上而下直接依赖：`Controller → Service → Mapper/DB` | 依赖倒置（DIP）：`Domain` 保持独立，由 `Infrastructure` 反向实现其接口 |
| **代码组织** | 多个业务方法集中在同一个 `ServiceImpl` 中，多人协作容易冲突 | 按领域边界与用例拆分（如 `CmdExe`/`QryExe`），职责单一 |
| **单测成本** | 偏高，往往需要启动 Spring 容器或连接外部依赖 | 较低，核心领域规则可在纯内存中毫秒级运行 |
| **上手门槛** | 低，新人很快能写出接口 | 偏高，初期类数量更多，需要团队对分层边界达成一致 |
| **适用场景** | 简单 CRUD、内部配置后台、早期快速试错的 MVP | 复杂核心业务（电商交易/履约/营销/金融/计费）、长周期多团队系统 |

选型时以业务复杂度为准：3 张表的内部配置后台用 MVC 半天就能交付，保持简单最合适；规则复杂、长期多人协作的核心系统，DDD 的收益会更明显。

#### 2）互联网大厂服务端偏好的语言与架构速览

> *注：以下内容结合阿里、美团、字节、腾讯等大厂公开技术博客、开源生态及社区常见资料整理。大厂内部不同业务线差异较大，以下仅作整体印象参考。*

| 互联网大厂 | 服务端主力语言 | 架构模式与工程偏好 | 典型业务特点 |
| :--- | :--- | :--- | :--- |
| **阿里巴巴 / 蚂蚁** | Java 为主力（开源了 Dubbo、RocketMQ、Nacos、COLA 等） | 推行 DDD 与分层规范较早且系统，既有《阿里巴巴 Java 开发手册》分层（引入 `Manager` 层），也有 COLA 等工程落地模板 | 淘宝/天猫复杂电商交易、多业务线定制、金融账务与物流 |
| **美团** | Java 为主力 | 重视 DDD 业务建模与落地，美团技术团队在点评交易、酒旅、外卖履约、用户中台等场景分享过较多实践 | 本地生活 O2O 履约链路长，状态流转与营销规则复杂 |
| **字节跳动** | Go 为主力（开源 Kitex / Hertz 等），辅以 Java / Python / C++ | 偏向务实和高效微服务治理，多数中后台与创新业务采用轻量分层；电商、支付、飞书等复杂核心域会按需引入 DDD 思想 | 短视频、直播、推荐、火山引擎及迭代较快的创新业务，注重高并发、低内存与交付速度 |
| **腾讯** | Java + Go + C++ 多语言共存 | 各业务线自治度高：微信与游戏底层（IEG）偏重 C++，金融支付广泛使用 Java 与严谨分层，云业务（CSIG）及新中后台大量使用 Go | 社交、游戏、云计算、支付，业务跨度大 |
| **京东 / 拼多多** | Java 为电商核心主力 | 京东零售在交易与供应链领域有较多 DDD 实践；拼多多整体偏向精简链路、注重性能与交付效率 | 大规模零售供应链、高并发促销交易 |

整体来看，复杂交易、金融账务、O2O 履约这类多规则叠加的业务，常见组合是 **Java + DDD（或严格分层）**；云原生基础设施、高吞吐网关和快速试错的创新业务，常见组合是 **Go + 轻量微服务分层**。

---

### 1.2 COLA 分层架构和 DDD 架构的区别与联系

刚开始学习时很容易疑惑：COLA 和 DDD 到底是什么关系？

两者属于**“理论方法论”与“工程落地架构”的配合关系**：DDD 负责提供设计思想（灵魂），COLA 负责提供具体的工程结构与工具（肉身）。

经典 DDD（Eric Evans 提出的体系）重点讲解**战略设计**（限界上下文、子域、统一语言）和**战术设计**（实体、值对象、聚合根、仓储、领域事件）。具体落到 Java 项目里，还需要回答一系列工程问题：
- Maven 划分几个子模块？
- 包名如何组织，`pom.xml` 依赖怎么写？
- 别人调我的 RPC 接口放哪，我调别人的 RPC 放哪？
- 同一个下单流程，不同业务线（如天猫、淘宝、1688）校验逻辑不同，怎么拆分扩展？

**COLA** 由阿里高级技术专家张建飞（Frank）提出，吸收了 **DDD、六边形架构、洋葱圈架构、整洁架构** 的共同思想（以业务为核心、隔离外部依赖、分离业务复杂度与技术复杂度），并沉淀为一套可直接落地的**应用架构规范 + Maven 脚手架 + 通用组件库**。

| 比较维度 | DDD（领域驱动设计） | COLA（整洁面向对象分层架构） |
| :--- | :--- | :--- |
| **本质属性** | 软件设计思想与方法论 | 应用架构规范 + Maven 脚手架 + 通用组件 |
| **关注重点** | 业务建模、限界上下文划分、聚合与领域模型设计 | 代码目录组织、模块单向依赖、业务与技术解耦、多业务扩展 |
| **分层表现** | 经典四层（用户接口层、应用层、领域层、基础设施层），偏概念，各团队实现有差异 | 明确的五层 + 启动模块（`adapter` / `client` / `app` / `domain` / `infrastructure` + `start`） |
| **演进方式** | 强调充血模型与完整建模，初期学习曲线较陡 | 支持渐进式落地，兼容 CQRS 读直通，方便从 MVC 平滑过渡 |
| **多业务扩展** | 依赖团队自行组合设计模式 | 提供扩展点机制（`@Extension` + `BizScenario`），按业务身份做多态扩展 |
| **开箱即用性** | 依赖架构师自行搭建工程模板 | 提供 `cola-archetypes` 脚手架，一条 Maven 命令即可生成项目骨架 |

打个比方，DDD 像是一套建筑设计理念（强调动静分区、采光通风和结构安全），COLA 则像配套的标准施工图纸和工具箱（明确房间尺寸、管线走法，并附上常用工具）。

---

## 二、COLA 架构全景介绍（基于 Alibaba COLA v5）

### 2.1 COLA 整体项目介绍

- **全称**：`COLA` = **C**lean **O**bject-Oriented and **L**ayered **A**rchitecture（整洁面向对象分层架构）。
- **开源仓库**：https://github.com/alibaba/COLA （作者：张建飞 / Frank，CSDN ID：`significantfrank`）。
- **两大组成部分**：
  1. **COLA 架构（`cola-archetypes`）**：定义清晰的应用分层结构、包规范以及一键生成项目的脚手架。
  2. **COLA 组件（`cola-components`）**：封装了一组低耦合通用组件（统一 DTO、异常、日志捕获、状态机、扩展点等），可以单独按需引入任意 Spring Boot 项目。

#### 架构的意义（摘自官方 README）

官方 README 对架构的定义非常简洁：
- **架构 = 要素 + 结构**（要素是组成系统的重要元素，结构是要素之间的关系）；
- **应用架构的意义**：定义一套良好的结构，治理应用复杂度，降低系统熵值，让代码从混乱状态走向有序状态。

<!-- 提示：以下官方图片引自 alibaba/COLA 仓库 README.md，发布 CSDN 前请预览确认是否需本地转存 -->
![架构的意义：从混乱走向有序](https://img-blog.csdnimg.cn/e27c22d706084ead900c8838326135f3.png)

![COLA 分层治理示意图](https://img-blog.csdnimg.cn/2020120918285068.png)

#### 版本演进速览（重点关注 v4 → v5）

网上不少文章仍基于早期的 COLA 2.x / 3.x，看当前仓库时记住这几个关键版本即可：
- **v3.1**：将 `controller` 改名为 `adapter`，呼应六边形架构的命名习惯。
- **v4.0**：将**应用架构模板**与**通用组件**拆开，去掉重型框架侵入，变为“脚手架 + 可插拔组件”。
- **v5.0（当前版本）**：
  1. 支持 **JDK 17+ 与 Spring Boot 3.x**；
  2. 新增 **`cola-archetype-light`**，支持单 Maven 模块下基于 package 的轻量级分层；
  3. 新增 `cola-component-unittest`，并增强 `cola-component-test-container` 对 JUnit 5 Extension 的支持。

另外，在最新的 COLA v5 官方 `README.md` 顶部，作者已经提到了 **Harness 工程**，将 COLA 视为对 AI 友好的应用架构。因为它的分层边界清晰、命名约定统一、核心领域无框架依赖，很适合用来约束 AI 编程（第 6 章会展开介绍）。

---

### 2.2 COLA 架构图、依赖图与仓库每个包的能力

#### 1）官方 COLA 架构图与脚手架结构图

以下是仓库 README 中给出的标准 COLA 核心架构图：

![COLA 核心架构图](https://img-blog.csdnimg.cn/6549230c6723448fb3ab51ca74829e80.png)

使用官方脚手架生成后的默认项目结构如下：

![COLA 脚手架生成的应用结构图](https://img-blog.csdnimg.cn/20201209192258840.png)

#### 2）仓库真实 Maven 模块依赖图

对照本地 `cola-samples/craftsman/*/pom.xml` 的 `<dependency>` 声明，实际的编译期模块依赖关系如下：

```mermaid
flowchart TB
    Start["start<br/>(启动类 + 配置文件 + 打包)"]
    Adapter["craftsman-adapter<br/>(HTTP / RPC / MQ / Job 入口)"]
    App["craftsman-app<br/>(ServiceImpl / CmdExe / QryExe / EventHandler)"]
    Client["craftsman-client<br/>(ServiceI / Cmd / Qry / CO / Event)<br/>零内部模块依赖"]
    Infra["craftsman-infrastructure<br/>(GatewayImpl / Mapper / RPC Client / DO / Convertor)"]
    Domain["craftsman-domain<br/>(Entity / VO / DomainService / Gateway 接口)<br/>零内部模块依赖"]

    Start --> Adapter
    Adapter --> App
    App --> Client
    App --> Infra
    App -.->|"经由依赖传递，写操作调接口"| Domain
    Infra -->|"implements (依赖倒置 DIP)"| Domain
    Infra --> Client
```

各子模块 `pom.xml` 实际声明的内部依赖：
- `start` → `craftsman-adapter`
- `craftsman-adapter` → `craftsman-app`
- `craftsman-app` → `craftsman-client`、`craftsman-infrastructure`
- `craftsman-infrastructure` → `craftsman-domain`、`craftsman-client`
- `craftsman-domain` → 零内部模块依赖（仅引入 `cola-component-dto`、`cola-component-exception`、`cola-component-domain-starter` 等轻量包）
- `craftsman-client` → 零内部模块依赖（仅引入 `cola-component-dto`）

> **关于 `craftsman-app` 依赖 `craftsman-infrastructure` 的说明**
> 1. 严格理论图里常把 `app` 画成只依赖 `domain`，运行时再由 `start` 装配 `infrastructure`。
> 2. 在 `craftsman` 的实际工程中，COLA 采用了务实的 **CQRS 读直通**做法：`ATAMetricQryExe`（列表查询）在 `app` 层直接注入了 `infrastructure` 里的 `MetricMapper` 查库返回 `CO`，兼顾查询简洁与性能；同时 `app` 通过依赖传递也能访问到 `domain`。
> 3. 编写写操作（`CmdExe`）时，保持通过 `domain` 层的 `Gateway` 接口访问外部存储。

> **两个容易混淆的 Maven 基础概念（学习时自己总结的笔记）**
> 1. **“A 依赖 B（`A → B`）”的含义**：在 Java/Maven 中，这代表编译期的代码可见性，即 **`A/pom.xml` 中声明了 `<dependency>B</dependency>`，并且 A 的源码顶部 `import` 了 B 中的类**（包括调用方法、用作参数返回值、以及 `implements` 实现接口）。所以 `infrastructure → domain` 表示 `infra` 引入了 `domain` 并实现其中的 `Gateway` 接口，`domain` 本身完全独立。
> 2. **Maven 循环依赖是模块级的**：哪怕类 A 引用了类 B、类 B 没有引用类 A，只要两个模块互相存在 `import`，就会形成模块级循环。比如仓库里已有 `infrastructure → client`（`infra` 需要发布 `client` 的事件或转换 `CO`），如果 `client` 中某个 `Cmd` 引用了 `infrastructure` 的 `DO`，Maven 在构建时会报 `cyclic reference`。

#### 3）COLA 仓库目录全景

拉取 `alibaba/COLA` 后，核心目录结构如下：

```text
COLA/
├── cola-archetypes/          # 【脚手架模板】用来通过 Maven 命令一键生成新项目的骨架
│   ├── cola-archetype-web/      # 标准多模块 Web 应用（含 adapter/app/client/domain/infrastructure/start）
│   ├── cola-archetype-service/  # 标准多模块纯后端服务（无 web adapter，适合纯 Dubbo/RPC 服务）
│   └── cola-archetype-light/    # COLA v5 新增！单模块、靠 package 轻量级分层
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
│   # （注：同级还包含 cola-components-bom 统一版本管理，以及 dev-util-archetypes 组件开发脚手架）
│
└── cola-samples/             # 【官方实战案例】
    ├── craftsman/            # 案例 1：阿里工匠/技术影响力评分系统（标准多 Maven 模块五层架构 + 模拟 RPC + CQRS）【本文主讲】
    └── charge/               # 案例 2：运营商套餐计费系统（COLA v5 单模块轻量分包示例，感兴趣可自行对照）
```

#### 4）三大目录能力速查

**① `cola-archetypes`（3 种脚手架选型）**

| 脚手架 | 模块形态 | 适用场景 | 特点 |
| :--- | :--- | :--- | :--- |
| **`cola-archetype-web`** | 6 个 Maven 子模块 | 带 HTTP Web 接口的标准后端应用 | 编译期模块物理隔离，依赖边界清晰 |
| **`cola-archetype-service`** | 5 个 Maven 子模块（无 web adapter） | 纯内部 RPC（Dubbo / gRPC）微服务 | 专注提供后端服务接口，适合中台或底层服务 |
| **`cola-archetype-light`** | 单 Maven 模块（按 package 分层） | 中小型服务、轻量迭代项目 | 目录简洁、切换方便，建议配合 ArchUnit 做包依赖检查 |

生成标准多模块 Web 项目的 Maven 命令（官方 `README.md` 示例）：

```bash
mvn archetype:generate \
    -DgroupId=com.alibaba.cola.demo.web \
    -DartifactId=demo-web \
    -Dversion=1.0.0-SNAPSHOT \
    -Dpackage=com.alibaba.demo \
    -DarchetypeArtifactId=cola-framework-archetype-web \
    -DarchetypeGroupId=com.alibaba.cola \
    -DarchetypeVersion=5.0.0
```

**② `cola-components`（5 个常用通用组件）**

这 5 个组件可以独立引入普通 Spring Boot 项目，建议配合各自的 `src/test` 单测一起看：

| 组件名 | 解决的问题 | 核心 API / 注解 | 电商场景举例 |
| :--- | :--- | :--- | :--- |
| **`cola-component-dto`** | 统一接口出入参包装规范 | `Response`、`SingleResponse<T>`、`MultiResponse<T>`、`PageResponse<T>`、`Command`、`Query` | 微服务接口统一返回 `SingleResponse<OrderCO>` 等结构 |
| **`cola-component-exception`** | 区分“业务可预期失败”与“系统技术故障” | `BizException`、`SysException`、`Assert` | 库存不足抛 `BizException`（常规返回）；DB 断连抛 `SysException`（触发告警） |
| **`cola-component-catchlog-starter`** | 统一捕获异常并记录入参、出参和耗时日志 | `@CatchAndLog` | 挂在 `app` 层 `XxxServiceImpl` 上，自动将异常转换为失败 `Response` |
| **`cola-component-statemachine`** | 规范复杂的状态流转，减少条件分支 | `StateMachineBuilder` | 订单状态流转（待支付→已支付→已发货→已完成/已取消），无状态、线程安全，支持导出 PlantUML 图 |
| **`cola-component-extension-starter`** | 隔离多业务线、多渠道的差异化逻辑 | `@Extension`、`BizScenario`、`ExtensionExecutor` | 天猫、淘宝、1688 下单校验规则按 `(bizId, useCase, scenario)` 坐标自动路由 |

其余 5 个组件：`domain-starter`（让 `@Entity` 支持 Spring 依赖注入）、`ruleengine`（轻量规则引擎）、`job`（任务辅助）、`test-container`（交互式单测容器）、`unittest`（v5 单测辅助），用到时再查即可。

**③ 本地运行 `craftsman` 的两个准备步骤**
- 先在 `cola-components/` 目录执行 `mvn clean install -DskipTests`，把 `5.x-SNAPSHOT` 快照依赖安装到本地 Maven 仓库；
- `craftsman` 使用 Spring Boot `2.7.5` 与 `javax.*` 注解（编译目标 1.8，JDK 17 环境可直接兼容），在 IDEA 里把 `cola-samples/craftsman` 作为独立 Maven 工程打开会更清晰。

---

## 三、项目分层深度拆解：每层的能力、边界与真实代码

本章采用 **“ `craftsman` 真实源码 + 电商订单场景”** 对照的方式，依次拆解 6 个模块。

> **`craftsman` 业务背景简介**：阿里内部的“工程师工匠 / 技术影响力评分系统”。员工手动填报 ATA 技术文章、专利、论文、技术分享、代码重构等指标（存本地数据库），系统再通过外部 RPC 拉取员工的代码 Bug 数和应用质量数据，最后按岗位角色（`DEV` / `QA` / `OTHER`）的权重计算综合技术得分（0~100 分）。

每一层统一按 **角色定位 → 职责清单 → 边界归属 → 常见子包 → 源码对照 → 常见疑问** 展开。

---

### 3.1 `adapter` 层（适配层 / 流量入口层）

- **角色定位**：承接所有外部流量的入口层，涵盖 HTTP、RPC 服务端、MQ 消费和定时任务触发。
- **职责清单**：
  - HTTP 接口接入（`web/`、`mobile/`、`wap/` 等多端适配）；
  - RPC 服务端入口（Dubbo / gRPC Provider，负责对外暴露服务）；
  - 外部 MQ 消费者（监听 RocketMQ / Kafka 消息）；
  - 定时任务触发入口（XXL-JOB / Quartz `JobHandler`）；
  - 基础入参格式校验（`@Valid`），将外部请求报文转成 `client` 层的 `Cmd` / `Qry` 并转发给 `XxxServiceI`；
  - 针对特定前端的展示对象适配（`CO → 某端 VO`）。
- **边界归属**：核心业务判断放到 `domain`，事务控制 `@Transactional` 放到 `app` 的 `CmdExe`，数据库访问和 `Mapper` 调用放到 `infrastructure`（或 CQRS 读直通 `QryExe`）。`adapter` 尽量保持轻薄。
- **常见子包**：
  ```text
  xxx-adapter/
  ├── web/        # PC/通用 HTTP Controller（如 MetricsController、OrderController）
  ├── mobile/     # App 端专属适配接口
  ├── wap/        # H5 / 小程序端专属适配接口
  ├── mq/         # 外部 MQ 消费者（如 PaySuccessMqConsumer）
  ├── job/        # 定时任务调度入口（如 OrderTimeoutJobHandler）
  └── rpc/        # 暴露给外部微服务的 RPC Provider（如 OrderDubboProvider）
  ```
- **真实源码对照**（`craftsman-adapter/.../web/MetricsController.java`，共 29 行）：
  ```java
  @RestController
  public class MetricsController {

      @Autowired
      private MetricsServiceI metricsService; // 注入 client 层接口

      @GetMapping(value = "/metrics/ata")
      public MultiResponse<ATAMetricCO> listATAMetrics(@RequestParam String ownerId){
          ATAMetricQry ataMetricQry = new ATAMetricQry();
          ataMetricQry.setOwnerId(ownerId);
          return metricsService.listATAMetrics(ataMetricQry);
      }

      @PostMapping(value = "/metrics/ata")
      public Response addATAMetric(@RequestBody ATAMetricAddCmd ataMetricAddCmd){
          return metricsService.addATAMetric(ataMetricAddCmd);
      }
  }
  ```
  对应到电商订单服务：`OrderController`（提交订单 HTTP）、`PaySuccessMqConsumer`（监听支付成功回调 MQ）、`OrderTimeoutJobHandler`（XXL-JOB 扫描超时未付订单），都是把外部触发转成 `Cmd` 后交给 `OrderServiceI`，统一归属 `order-adapter`。

- **常见疑问**：
  - **Q1：为什么有些微服务项目里找不到 `Controller`？**
    A：纯后端微服务（如用 `cola-archetype-service` 创建的项目）通常通过 RPC Provider、MQ Consumer 或 XXL-JOB Handler 承接流量，入口就在 `adapter` 对应的子包里（部分 Dubbo 项目也会直接在 `app` 层的 `XxxServiceImpl` 上加 `@DubboService` 暴露 `client` 接口）。
  - **Q2：`adapter/mq`（外部 MQ 消费者）和 `app/event/handler`（领域事件处理器）怎么区分？**
    A：可以看类上标注的框架注解。带有 `@PostMapping`、`@RocketMQMessageListener`、`@KafkaListener`、`@XxlJob` 等外部接入注解的入口类归入 `adapter`；`app/event/handler` 专注事件触发后的业务编排，相当于事件版的 `CmdExe`。使用外部 MQ 时，两者串联配合：`PaySuccessMqConsumer (adapter)` 接收并反序列化消息，随后调用 `OrderPaidEventHandler` 或 `OrderServiceI (app)` 执行编排。

---

### 3.2 `client` 层（对外契约层）

- **角色定位**：系统的对外接口契约，打包为轻量的 `xxx-client.jar` 发布到 Maven 私服，供上游微服务引入以调用 RPC 或订阅事件。
- **职责清单**：
  - 对外服务接口 `XxxServiceI`；
  - 写命令入参 `XxxCmd`、读查询入参 `XxxQry`；
  - 对外返回的客户端对象 `XxxCO`（广义 `DTO`）；
  - 跨服务共享的领域事件数据结构 `XxxEvent`；
  - 需要上游调用方精确识别的对外 `ErrorCode` 枚举（如 `cola-archetype-web` 的做法）。
- **边界归属**：`client` 保持零内部模块依赖，只放纯接口和轻量数据结构；具体实现放到 `app`，领域实体放到 `domain`，数据库 `DO` 放到 `infrastructure`。
- **常见子包**：
  ```text
  xxx-client/
  ├── api/                  # 服务契约接口（如 MetricsServiceI、OrderServiceI）
  └── dto/                  # 入参 Cmd / Qry（如 ATAMetricAddCmd、ATAMetricQry）
      ├── clientobject/     # 出参视图 CO（如 ATAMetricCO、UserProfileCO）
      ├── data/             # 部分脚手架在此放 CO 与对外 ErrorCode
      └── domainevent/      # 领域事件数据结构（如 MetricItemCreatedEvent、OrderPaidEvent）
  ```
- **真实源码对照**：
  ```java
  // 1. 服务契约：craftsman-client/.../api/MetricsServiceI.java
  public interface MetricsServiceI {
      Response addATAMetric(ATAMetricAddCmd cmd);
      Response deleteMetric(MetricDeleteCmd cmd);
      MultiResponse<ATAMetricCO> listATAMetrics(ATAMetricQry ataMetricQry);
      // ... 其余指标新增接口
  }

  // 2. 写命令入参：craftsman-client/.../dto/ATAMetricAddCmd.java
  @Data
  public class ATAMetricAddCmd extends CommonCommand {
      @NotNull
      private ATAMetricCO ataMetricCO;
  }

  // 3. 领域事件：craftsman-client/.../dto/domainevent/MetricItemCreatedEvent.java
  @Data
  public class MetricItemCreatedEvent {
      private String id;
      private String userId;
      private String mainMetricType;
  }
  ```

- **常见疑问**：
  - **Q1：`client` 和 `adapter` 都处于系统外围，区别是什么？**
    A：`client` 是编译期的静态契约（给调用方引用的接口 jar 包），`adapter` 是运行时的流量入口（实际接收网络请求或 MQ 消息的代码）。例如购物车服务通过 Dubbo 调用订单服务下单时，只需要在 `pom.xml` 引入 `order-client`。
  - **Q2：领域事件（`DomainEvent`）的类型和处理方法？**
    A：领域事件是记录“业务里刚发生的事实”的过去式 POJO（如 `OrderPaidEvent`），本质用于解耦，本身不绑定 MQ。按监听方范围分为两类：
    - **同服务内的领域事件（进程内解耦）**：无需 MQ，直接用 Spring `ApplicationEventPublisher` 发布，在 `app/event/handler` 用 `@EventListener`（涉及事务推荐 `@TransactionalEventListener(AFTER_COMMIT)`）按事件 Class 类型监听；一件事建一个独立事件类防串台，若绝不对外暴露可只放 `domain`；
    - **跨服务的领域事件（对外广播 / 集成事件）**：通过 `infrastructure` 的 `DomainEventPublisher` 发往 RocketMQ / Kafka，下游在 `adapter/mq` 消费；COLA 务实约定将其统一放 `client/dto/domainevent/`，便于下游引入 `xxx-client` 直接反序列化。
  - **Q3：为什么 `OrderCreateCmd` 里要定义独立的子 `DTO` / `CO`，而不直接嵌套 `List<OrderItemDO>`？**
    A：一是为了隔离底层表结构，让上游引入 `order-client` 时保持轻量，避免把 MyBatis 和数据库驱动传递出去；二是 `order-infrastructure` 本身已经依赖了 `order-client`，反向引入 `DO` 会造成 Maven 模块级循环依赖。

---

### 3.3 `app` 层（应用编排层）

- **角色定位**：业务用例的流程编排层。负责调度领域对象、控制数据库事务、发布或响应事件、组装返回值，类似“导演”角色。
- **职责清单**：
  - **门面服务 `XxxServiceImpl`**：实现 `client` 层的 `XxxServiceI`，挂 `@CatchAndLog` 统一记录日志与捕获异常，方法体只做路由转发；
  - **写命令执行器 `XxxCmdExe`**：按固定节奏编排写用例：
    `前置校验 → 调 Gateway 加载领域对象并判空 → 调 Entity / DomainService 执行核心规则 → 调 Gateway 落库（@Transactional） → 发领域事件 / 返回 Response`；
  - **读查询执行器 `XxxQryExe`**：负责只读查询（CQRS 读直通，直接查 `Mapper` / ES / Redis 拼装 `CO`）；
  - **领域事件处理器 `event/handler/XxxEventHandler`**：接收领域事件并编排后续用例；
  - **事务控制**：`@Transactional`（或 `TransactionTemplate`）；
  - **对象组装 `assembler`**：负责 `Entity ↔ CO` 转换。
- **边界归属**：每个业务用例拆成独立的 `CmdExe` / `QryExe`，避免单个 `ServiceImpl` 过度膨胀；核心业务算法（如满减叠加、状态流转规则、加权算分）归入 `domain`。
- **常见子包**：
  ```text
  xxx-app/
  ├── service/          # 门面实现类（MetricsServiceImpl，转发 + @CatchAndLog）
  ├── command/          # 写命令执行器（ATAMetricAddCmdExe、RefreshScoreCmdExe）
  │   └── query/        # 读查询执行器（ATAMetricQryExe、UserProfileListQryExe）
  ├── event/handler/    # 领域事件处理器（MetricItemCreatedHandler）
  └── assembler/        # （可选）Entity ↔ CO 对象拼装器
  ```
- **真实源码对照**：

  **1）门面路由 `MetricsServiceImpl.java`（片段）**
  ```java
  @Service
  @CatchAndLog // 自动记录入参/出参/耗时日志，并将异常包装为 Response
  public class MetricsServiceImpl implements MetricsServiceI {

      @Resource
      private ATAMetricAddCmdExe ataMetricAddCmdExe;
      @Resource
      private ATAMetricQryExe ataMetricQryExe;

      @Override
      public Response addATAMetric(ATAMetricAddCmd cmd) {
          return ataMetricAddCmdExe.execute(cmd);
      }

      @Override
      public MultiResponse<ATAMetricCO> listATAMetrics(ATAMetricQry ataMetricQry) {
          return ataMetricQryExe.execute(ataMetricQry);
      }
  }
  ```
  把 9 个接口分别拆成独立的 `XxxCmdExe` 后，每个文件只有 30~80 行，遵循单一职责原则，多人并行开发同一个模块时 Git 冲突也会少很多。

  **2）写命令编排 `RefreshScoreCmdExe.java`（刷新员工总分主干）**
  ```java
  @Component
  public class RefreshScoreCmdExe {
      @Resource private UserProfileGateway userProfileGateway; // 依赖 domain 接口
      @Resource private MetricGateway metricGateway;           // 依赖 domain 接口

      public Response execute(RefreshScoreCmd cmd) {
          UserProfile userProfile = getUserProfile(cmd); // 1. 查档案 + 判空（Assert.notNull）
          calculateScore(userProfile);                   // 2. 加载4维指标(含外部RPC) -> 调 userProfile.calculateScore()
          update(userProfile);                           // 3. 落库更新
          return Response.buildSuccess();
      }
  }
  ```

  **3）读查询直通 `ATAMetricQryExe.java`（共 33 行）**
  ```java
  @Component
  public class ATAMetricQryExe {
      @Resource
      private MetricMapper metricMapper; // 直接注入 Mapper 查询

      public MultiResponse<ATAMetricCO> execute(ATAMetricQry cmd) {
          List<MetricDO> metricDOList = metricMapper.listBySubMetric(
                  cmd.getOwnerId(), SubMetricType.ATA.getMetricSubTypeCode());
          List<ATAMetricCO> ataMetricCOList = new ArrayList<>();
          metricDOList.forEach(metricDO -> {
              ATAMetricCO ataMetricCO = JSON.parseObject(metricDO.getMetricItem(), ATAMetricCO.class);
              ataMetricCO.setOwnerId(metricDO.getUserId());
              ataMetricCOList.add(ataMetricCO);
          });
          return MultiResponse.of(ataMetricCOList);
      }
  }
  ```

  **4）领域事件处理器 `MetricItemCreatedHandler.java`**
  ```java
  @CatchAndLog
  public class MetricItemCreatedHandler {
      @Autowired
      private UserProfileServiceI userProfileService;

      public Response execute(MetricItemCreatedEvent event) {
          RefreshScoreCmd cmd = new RefreshScoreCmd(event.getUserId());
          userProfileService.refreshScore(cmd); // 新增指标后，异步触发重算总分
          return Response.buildSuccess();
      }
  }
  ```

- **常见疑问**：
  - **Q1：算分和算折扣放进 `domain` 之后，`app` 层承担什么职责？和传统 MVC 的 Service 是什么对应关系？**
    A：传统 MVC 里 2000 行的 `ServiceImpl` 在 COLA 中拆成了三部分：核心业务规则进 `domain`，SQL / 外部 RPC / DO 转换进 `infrastructure`，**流程编排、事务控制和事件联动**按用例拆成 50~80 行的 `XxxCmdExe` 留在 `app`。`domain` 实体只做纯内存计算，依赖 `app` 把查询、计算、落库和通知串联起来。
  - **Q2：什么是“CQRS 读直通”？**
    A：**CQRS** 全称 Command Query Responsibility Segregation（命令与查询职责分离），也就是把写链路和读链路分开处理：
    - 写操作（`CmdExe`）经过 `domain` 和 `Gateway`，保障业务规则和数据一致性；
    - 纯读操作（`QryExe`）如后台分页列表、多表关联搜索、导出报表，直接调用 `Mapper`（或 ES / Redis）取出数据转成 `CO` 返回，避免为展示几个字段去组装大批完整聚合根，减少 N+1 SQL 问题。
  - **Q3：不同种类的校验逻辑分别放哪一层？**
    A：我刚开始学习时曾把“满 200 减 30”归到 `app`，觉得未来优惠种类会不断扩展。后来梳理清楚了：越复杂、越容易扩展的核心业务规则，越适合放在 `domain` 里用策略或规则链管理，这样购物车试算、结算预览、提交订单、秒杀下单都能直接复用，也能跑纯内存单测。常见 6 类校验归属如下：

    | 校验类型 | 归属层 | 典型例子 |
    | :--- | :--- | :--- |
    | **入参格式 / 非空校验** | `client`（注解）+ `adapter`（`@Valid`） | `skuId` 非空、手机号正则、购买数量 > 0 |
    | **幂等防重** | `adapter` / `app`（AOP `@Idempotent`） | Redis 分布式锁 / 幂等表防重复下单 |
    | **系统登录 / 接口角色鉴权** | 网关 / `adapter` | JWT Token 校验、接口角色检查 |
    | **查库结果判空** | `app`（`CmdExe`） | `Assert.notNull(userProfile, "用户不存在")` |
    | **业务归属与资格规则** | `domain` | 仅订单本人可取消、黑钻会员专属商品资格 |
    | **核心 / 易变业务规则** | `domain`（策略 / 规则链） | 满 200 减 30、VIP 折上折、状态流转合法性 |

  - **Q4：`BizException` 和 `SysException` 如何流转？**
    A：`domain` 规则校验失败时抛出 `BizException`；`infrastructure` 遇到 DB 断连或 RPC 超时等技术异常时抛出 `SysException`；`app` 门面上的 `@CatchAndLog` 统一捕获、打日志并转为 `Response.buildFailure(errCode, errMsg)`；`adapter` 层配置 `@RestControllerAdvice` 兜底处理参数校验等 Web 异常。

---

### 3.4 `domain` 层（核心领域层）

- **角色定位**：整个系统的业务核心。查看 `craftsman-domain/pom.xml` 可以看到，它只引入了轻量级 DTO、异常、日志接口等基础包，保持与 Web 框架、ORM、数据库驱动和中间件解耦。底层存储从 MyBatis 换成 JPA，或者 RPC 从 Dubbo 换成 gRPC，这一层代码都可以保持稳定。
- **职责清单**：
  - **充血实体 `Entity`**：拥有唯一 ID 和核心业务方法；
  - **值对象 `ValueObject`**：无唯一 ID、不可变、封装成组字段或专用运算；
  - **领域服务 `DomainService`**：协调多个实体协作的纯业务逻辑；
  - **网关接口 `gateway/XxxGateway`**：定义领域层需要的外部能力契约；
  - **工厂 `Factory`**：封装复杂对象的创建或策略路由（如 `craftsman` 的 `WeightFactory`）；
  - **策略 / 规则链 `Rule`**：将多分支业务规则拆分为独立可扩展的类。
- **边界归属**：`domain` 专注纯内存业务表达；所有 I/O 操作、中间件客户端和 ORM 注解统一放在 `infrastructure`。
- **常见子包**：
  ```text
  xxx-domain/
  ├── gateway/          # 纯接口（MetricGateway、UserProfileGateway、InventoryGateway）
  ├── user/             # 按业务子域分包：Entity + Role 枚举（UserProfile）
  ├── metrics/          # 指标领域模型 + 算分规则
  │   ├── techinfluence/# ATAMetric / ATAMetricItem ...
  │   └── weight/       # Weight 策略 + WeightFactory 工厂
  └── order/            # （电商示例）Order 实体 / Money 值对象 / PricingDomainService / rule/
  ```

#### `domain` 层的 5 个核心设计要点

##### 1）依赖倒置（DIP）：`Gateway` 接口归属 `domain`
在传统三层里，`Service` 直接依赖底层的 `Mapper`。在 COLA 中，遵循“接口所有权归调用方”的原则：`domain` 在 `domain/gateway/MetricGateway.java` 中按业务语义定义方法（如 `getBugMetric(userId)`），`infrastructure` 编写 `MetricGatewayImpl implements MetricGateway` 负责具体实现，运行时由 Spring 完成注入。

##### 2）充血模型：把核心行为放回实体
先看 `craftsman` 中的真实实体 `UserProfile.java`（`craftsman-domain/.../domain/user/UserProfile.java`）：

```java
@Data
@Entity
public class UserProfile {
    private String userId;
    private double totalScore;
    private AppQualityMetric appQualityMetric;
    private InfluenceMetric influenceMetric;
    // ... 其余两维指标

    private static final double MAXIMUM_SCORE = 100;
    private static final double MINIMUM_SCORE = 0;

    // 算分与边界截断逻辑内聚在实体自身方法中
    public void calculateScore() {
        calculateTechInfluenceScore();
        calculateTechContributionScore();
        calculateDevQualityMetric();
        calculateAppQualityMetric();
        calculateTotalScore();
    }

    private void calculateTotalScore() {
        totalScore = round(this.techInfluenceScore) * influenceMetric.getWeight()
                + round(this.techContributionScore) * contributionMetric.getWeight()
                + round(this.devQualityScore) * devQualityMetric.getWeight()
                + round(this.appQualityScore) * appQualityMetric.getWeight();
    }

    private double round(double score) {
        if (score > MAXIMUM_SCORE) return MAXIMUM_SCORE;
        if (score < MINIMUM_SCORE) return MINIMUM_SCORE;
        return score;
    }
}
```

再对照一个**电商“取消订单”**的改写示例：

```java
// 传统 MVC 贫血写法：Service 里集中做 get + if + set
public void cancelOrder(Long orderId, String reason) {
    Order order = orderMapper.selectById(orderId);
    if (order == null) throw new BizException("订单不存在");
    if (order.getStatus() != UNPAID && order.getStatus() != PAID_NOT_SHIPPED) {
        throw new BizException("当前状态不允许取消");
    }
    order.setStatus(CANCELLED);
    order.setCancelReason(reason);
    order.setCancelTime(LocalDateTime.now());
    orderMapper.updateById(order);
    inventoryFeign.releaseStock(order.getItems());
}

// COLA 充血写法：domain/order/Order.java（由实体保护自身状态不变式）
public void cancel(String reason) {
    if (this.status != OrderStatus.UNPAID && this.status != OrderStatus.PAID_NOT_SHIPPED) {
        throw new BizException("ORDER_CANNOT_CANCEL", "当前状态不允许取消");
    }
    this.status = OrderStatus.CANCELLED;
    this.cancelReason = reason;
    this.cancelTime = LocalDateTime.now();
}

// app/command/OrderCancelCmdExe.java（负责编排与事务）
@Transactional(rollbackFor = Exception.class)
public Response execute(OrderCancelCmd cmd) {
    Order order = orderGateway.getById(cmd.getOrderId());   // 前段：查库
    Assert.notNull(order, "订单不存在");                     // 前段：判空
    order.cancel(cmd.getReason());                          // 中段：实体执行核心规则
    orderGateway.save(order);                               // 后段：落库
    inventoryGateway.releaseStock(order.getItems());        // 后段：调外部 RPC / 发事件
    return Response.buildSuccess();
}
```

> **拆分口诀**：前后两头留在 `CmdExe`（前面查库判空，后面落库、调 RPC 和发事件），中间的状态校验与字段联动放进 `Entity`，用业务动词方法（如 `order.cancel()`）替代零散的 `setter`。同时保持实体纯内存运行，把数据库 `Mapper` 和静态工具拆分到合理位置。

##### 3）实体（`Entity`）与值对象（`ValueObject`）
区分两者的核心标准是**是否存在需要追踪生命周期的唯一 ID**：
- `Order`、`UserProfile` 属于**实体**：即使收货地址发生修改，只要 `orderId` 相同，依然是同一笔订单。
- `Money`（金额 + 币种）、`ShippingAddress`（省市区 + 街道）属于**值对象**：无独立 ID，所有属性值相等即视为等价。

整理 3 个实际落地时的要点：
1. **持久化方式**：值对象同样会存库，只是通常随主表一起存储，落库时由 `Convertor` 拍平为多个列（如 `province` / `city` / `detail`）或存为 JSON 列。
2. **不可变设计**：值对象推荐设为不可变（`final` 字段、提供计算方法），在 `domain` 实体内部调用 `totalPrice.subtract(discount)` 返回新的 `Money` 对象进行整体替换，避免引用共享带来的意外修改。
3. **适用范围**：优先用于成组绑定字段（`ShippingAddress`）、易错运算（`Money`）、带固定格式校验的概念（`PhoneNumber`、`DateRange`）；像 `String remark` 这类普通文本字段直接保持基础类型即可。

##### 4）`Entity` 与 `DomainService` 的分工
- **单实体内部行为**：直接写在 `Entity` 里（如 `order.cancel()`、`userProfile.calculateScore()`）。
- **跨多个实体协作的纯业务规则（无 I/O）**：抽成 `DomainService`。例如电商的 `PricingDomainService`，需要同时结合 `Order`、`Member`（会员等级）和 `Coupon`（优惠券）三个实体计算折后价，放在领域服务里职责最清晰。

##### 5）策略 / 工厂与规则链模板
在 `craftsman` 中，不同岗位（`DEV` / `QA` / `OTHER`）的四维权重配比不同，源码使用 `Weight` 策略配合 `WeightFactory` 工厂做路由（`craftsman-domain/.../weight/WeightFactory.java`）：

```java
public class WeightFactory {
    public static Weight get(Role role) {
        if (role == Role.DEV) return DevWeight.singleton;
        if (role == Role.QA)  return QAWeight.singleton;
        return OtherWeight.singleton;
    }
}
```

在**电商优惠叠加算价**场景中（例如 500 元商品依次经过：**满 300 减 50 → VIP 95 折 → 20 元无门槛红包且最低兜底 0 元**），可以使用下面这套 4 件套规则链写法（统一放在 `domain/order/rule/`）：

```java
// 1. Context：承载沿链路逐步变化的剩余金额
@Data
public class PriceContext {
    private BigDecimal remainingAmount;
    private boolean vip;
    private BigDecimal redPacketAmount;
}

// 2. Rule 接口：定义优先级与单条规则计算方法
public interface DiscountRule {
    int priority();                 // 数字越小越先执行
    void apply(PriceContext ctx);
}

// 3. 具体规则类：每条优惠规则拆为独立小类
public class FullReductionRule implements DiscountRule {
    public int priority() { return 1; }
    public void apply(PriceContext ctx) {
        if (ctx.getRemainingAmount().compareTo(new BigDecimal("300")) >= 0) {
            ctx.setRemainingAmount(ctx.getRemainingAmount().subtract(new BigDecimal("50")));
        }
    }
}

public class VipDiscountRule implements DiscountRule {
    public int priority() { return 2; }
    public void apply(PriceContext ctx) {
        if (ctx.isVip()) {
            ctx.setRemainingAmount(ctx.getRemainingAmount()
                    .multiply(new BigDecimal("0.95"))
                    .setScale(2, RoundingMode.HALF_UP));
        }
    }
}

public class RedPacketRule implements DiscountRule {
    public int priority() { return 3; }
    public void apply(PriceContext ctx) {
        BigDecimal after = ctx.getRemainingAmount().subtract(ctx.getRedPacketAmount());
        ctx.setRemainingAmount(after.max(BigDecimal.ZERO)); // 兜底不为负
    }
}

// 4. CompositeRule：按 priority 排序后依次执行
public class CompositeDiscountRule {
    private final List<DiscountRule> rules;
    public CompositeDiscountRule(List<DiscountRule> rules) {
        this.rules = rules.stream()
                .sorted(Comparator.comparingInt(DiscountRule::priority))
                .toList();
    }
    public void execute(PriceContext ctx) {
        for (DiscountRule rule : rules) {
            rule.apply(ctx);
        }
    }
}
```
后续新增“品类券”时，只需新增一个 `CategoryCouponRule` 加入规则集合，原有规则类保持不变，符合开闭原则。

##### 附：无 Spring 的纯内存单元测试
由于 `domain` 独立于框架，打开 `craftsman-domain/src/test/.../ATAMetricTest.java`，直接点击运行就能在毫秒级验证核心算分逻辑：

```java
public class ATAMetricTest {
    @Test
    public void testPopularScore() {
        ATAMetricItem item = new ATAMetricItem("article", 100, 500, 75, 15);
        Assert.assertEquals(5.5, item.calculateScore(), 0.01);
    }
}
```

---

### 3.5 `infrastructure` 层（基础设施层）

- **角色定位**：负责与数据库、Redis、MQ、外部微服务 RPC、对象存储等中间件打交道，同时承担**防腐层（ACL, Anti-Corruption Layer）**的翻译工作。
- **职责清单**：
  - `GatewayImpl`：实现 `domain/gateway` 中定义的接口；
  - 数据库持久化：MyBatis `Mapper`、XML、表结构映射对象 `DO`；
  - **外部 RPC 客户端（我调别人）**：`@DubboReference`、`@FeignClient`、`RestClient` 以及外部报文 `DO` 到领域对象的翻译；
  - 数据转换器 `Convertor`（`DO ↔ Entity`）；
  - 领域事件发送器 `DomainEventPublisher`（对接 RocketMQ / Kafka / Spring Event）；
  - 中间件配置 `config/`（数据源、Redis、MQ、MyBatis 等 Bean 装配）以及各类 `XxxTemplate`。
- **边界归属**：`GatewayImpl` 专注数据存取、报文格式翻译、超时重试与异常转译；核心业务决策逻辑统一放在 `domain`。
- **常见子包**：
  ```text
  xxx-infrastructure/
  ├── gatewayimpl/
  │   ├── MetricGatewayImpl.java       # 实现 domain 的 MetricGateway 接口
  │   ├── database/                    # MyBatis Mapper + dataobject/ (MetricDO)
  │   └── rpc/                         # 外部 RPC Client (BugMetricMapper) + dataobject/ (BugMetricDO)
  ├── convertor/                       # DO ↔ Entity 转换器（MetricConvertor）
  ├── common/
  │   ├── event/DomainEventPublisher   # 领域事件发送器（生产对接 RocketMQ/Kafka）
  │   └── exception/ErrorCode          # 内部错误码
  └── config/                          # 技术 Bean 装配（CraftsmanConfig / RedisConfig）
  ```
- **真实源码对照**（`craftsman` 的落库与模拟外部 RPC 防腐）：

  **1）模拟跨系统 RPC 调用（`gatewayimpl/rpc/BugMetricMapper.java`）**
  ```java
  /**
   * 模拟一个 RPC 的 Tunnel，也是日常业务中非常常见的场景。
   * 假设 Bug 数和代码 checkin 数在另外一个系统中，没有存在本地，需要通过 RPC 调用才能获取。
   */
  @Component
  public class BugMetricMapper {
      public BugMetricDO getByUserId(String userId) {
          BugMetricDO bugMetricDO = new BugMetricDO();
          bugMetricDO.setBugCount(3);
          bugMetricDO.setCheckInCodeCount(1500);
          return bugMetricDO;
      }
  }
  ```

  **2）`MetricGatewayImpl.java`（落库 + 发布事件 + RPC 防腐翻译）**
  ```java
  @Component
  @Slf4j
  public class MetricGatewayImpl implements MetricGateway { // 实现 domain 接口
      @Resource private MetricMapper metricMapper;
      @Resource private BugMetricMapper bugMetricMapper;
      @Resource private DomainEventPublisher domainEventPublisher;

      @Override
      public void save(MetricItem metricItem) {
          MetricDO metricDO = MetricConvertor.toDataObject(metricItem); // 领域对象 -> DB对象
          metricMapper.create(metricDO);                                // MyBatis 落库

          // 构造并发布领域事件（DomainEventPublisher 注释写明：生产环境应发往 MQ 中间件）
          MetricItemCreatedEvent event = new MetricItemCreatedEvent();
          event.setId(metricDO.getId());
          event.setUserId(metricDO.getUserId());
          event.setMainMetricType(metricDO.getMainMetric());
          domainEventPublisher.publish(event);
      }

      @Override
      public BugMetric getBugMetric(String userId) {
          // 调用外部 RPC 拿到对方的 BugMetricDO，转换为我方 domain 的 BugMetric
          BugMetricDO bugMetricDO = bugMetricMapper.getByUserId(userId);
          BugMetricItem item = new BugMetricItem(bugMetricDO.getBugCount(), bugMetricDO.getCheckInCodeCount());
          BugMetric bugMetric = new BugMetric();
          bugMetric.addMetricItem(item);
          return bugMetric;
      }
  }
  ```
  这样做的好处很直接：哪怕下游“库存微服务”后续从 OpenFeign HTTP 迁移到 Dubbo，或者把返回字段 `remainQty` 改名为 `availableStock`，只需修改 `infrastructure` 里的 `InventoryGatewayImpl` 翻译逻辑，`domain` 和 `app` 代码都可以保持原样。

- **常见疑问**：
  - **Q1：跨微服务 RPC 调用怎么分两处放？**
    A：按调用方向区分即可：
    - **别人调我（RPC 服务端 / Provider）**：契约放 `client`，入口放 `adapter`（或由 `app` 门面加 `@DubboService` 暴露）；
    - **我调别人（RPC 客户端 / Consumer）**：抽象接口 `InventoryGateway` 放 `domain`，`@DubboReference` / `@FeignClient` 实现放 `infrastructure`。
  - **Q2：`RestTemplate`、`RedisTemplate`、`RocketMQTemplate` 属于哪一类？**
    A：它们是 Spring 生态中用于操作中间件或外部系统的**客户端工具 Bean**（封装了建连、序列化、发请求、关连等通用流程），统一放在 `infrastructure` 使用。常见的例外是 `TransactionTemplate`（编程式事务工具），适合在 `app` 层的 `CmdExe` 里使用。
  - **Q3：为什么 `ErrorCode` 在不同项目里位置不同？**
    A：按可见范围决定：
    - **放 `client`（如 `cola-archetype-web`）**：上游微服务调用方需要根据你的错误码做分支判断（如 `ORDER_STOCK_NOT_ENOUGH`）时，错误码属于对外契约，放在 `client` 最合适；
    - **放 `domain` 或 `infrastructure`（如 `craftsman` 的 `common/exception/ErrorCode.java`）**：用于内部错误标识。如果 `domain` 里的实体方法需要引用该枚举，建议直接放在 `domain` 或 `client`，保持 `domain` 零内部依赖。

---

### 3.6 `start` 模块（启动与装配模块）

- **角色定位**：应用的启动与打包入口，负责把各层模块装配起来并加载运行配置。
- **包含内容**：
  - Spring Boot 启动类 `Application.java`；
  - 全局与多环境配置文件 `application.yml` / `bootstrap.yml`（Nacos 注册与配置中心、数据源、Redis、RocketMQ、日志配置都集中在这里）；
  - `spring-boot-maven-plugin` 打包配置；
  - 端到端集成测试（如 `MetricTunnelTest`）。
- **真实源码对照**（`cola-samples/craftsman/start/.../Application.java`）：
  ```java
  // scanBasePackages 同时扫描业务包和 com.alibaba.cola，使 @CatchAndLog 等组件生效
  @SpringBootApplication(scanBasePackages = {"com.alibaba.craftsman", "com.alibaba.cola"})
  @MapperScan("com.alibaba.craftsman.gatewayimpl.database")
  @Slf4j
  public class Application {
      public static void main(String[] args) {
          SpringApplication.run(Application.class, args);
      }
  }
  ```
- **单独拆分的好处**：把业务代码和部署配置隔离开。同一套 `app + domain + infra`，后续可以按需拆出 `start-web`（对外提供 HTTP）和 `start-job`（运行定时任务或 MQ 消费）两个独立部署包。

---

### 3.7 本章总结：五层总览、调用顺序与推荐观看顺序

#### 1）COLA 六大模块职责总览

| 模块 / 层级 | 定位 | 核心职责 | 常见外移边界（对应归属） | 电商“订单服务”示例 |
| :--- | :--- | :--- | :--- | :--- |
| **`adapter`** | 外部流量入口 | HTTP `Controller`、RPC Provider、MQ `Consumer`、XXL-JOB `JobHandler` | 业务规则放 `domain`；事务放 `app`；DB 访问放 `infra` | `OrderController`、`PaySuccessMqConsumer`、`OrderTimeoutJobHandler` |
| **`client`** | 对外静态契约（打 jar） | `XxxServiceI`、`Cmd`、`Qry`、`CO`、`DomainEvent`、对外 `ErrorCode` | 保持零内部模块依赖；实现放 `app` | `order-client` 给购物车服务引入调 Dubbo |
| **`app`** | 业务编排层 | `ServiceImpl`（`@CatchAndLog`）、`CmdExe`、`QryExe`（CQRS）、`EventHandler`、`@Transactional` | 按用例拆独立 `Exe`；核心算法放 `domain` | `OrderCreateCmdExe` 串联查商品、算价、锁库存、落库、发事件 |
| **`domain`** | 核心业务层 | 充血 `Entity`、值对象 `VO`、`DomainService`、`Gateway` 接口、`Factory`、规则链 | 保持纯内存与零框架依赖；I/O 实现放 `infra` | `Order.cancel()`、`Money`、`PricingDomainService`、`InventoryGateway` |
| **`infrastructure`** | 基础设施与防腐层 | `GatewayImpl`、DB `Mapper`/`DO`、外部 RPC Client、`Convertor`、MQ 发送、`config` | 专注存取与格式翻译；业务决策放 `domain` | `InventoryGatewayImpl` 调库存 Feign 并翻译报文 |
| **`start`** | 启动与装配模块 | `Application`、`application.yml` / Nacos 配置、打包插件 | 专注装配与配置；业务放内层模块 | `OrderApplication` 启动类与多环境配置 |

#### 2）完整运行时调用顺序

先看 **`craftsman` 新增一条 ATA 文章指标** 的运行时序：

```mermaid
sequenceDiagram
    autonumber
    participant Client as 前端 / 上游调用方
    participant Ctrl as MetricsController<br/>(adapter 层)
    participant Svc as MetricsServiceImpl<br/>(app 层 · 门面)
    participant Exe as ATAMetricAddCmdExe<br/>(app 层 · 执行器)
    participant Domain as ATAMetricItem<br/>(domain 层)
    participant Gw as MetricGatewayImpl<br/>(infrastructure 层)
    participant DB as MetricMapper<br/>(MySQL)
    participant Evt as DomainEventPublisher<br/>(MQ / 事件总线)

    Client->>Ctrl: POST /metrics/ata (ATAMetricAddCmd)
    Ctrl->>Svc: metricsService.addATAMetric(cmd)
    Note over Svc: @CatchAndLog 自动打日志 + 异常转 Response
    Svc->>Exe: ataMetricAddCmdExe.execute(cmd)
    Exe->>Domain: 组装领域对象 ATAMetricItem + 挂载度量树
    Exe->>Gw: metricGateway.save(ataMetricItem)
    Note over Exe,Gw: 依赖倒置：Exe 只依赖 domain 的 MetricGateway 接口
    Gw->>Gw: MetricConvertor.toDataObject() 转成 MetricDO
    Gw->>DB: metricMapper.create(metricDO) 落库
    Gw->>Evt: publish(MetricItemCreatedEvent)
    Evt-->>Client: 异步由 MetricItemCreatedHandler 触发重算总分
```

再对照**电商“创建订单”**的全景结构：

```mermaid
flowchart TB
    subgraph 入口层["1. adapter（外部触发入口）"]
        A1["OrderController (HTTP)"]
        A2["OrderDubboProvider (RPC)"]
        A3["PaySuccessMqConsumer (RocketMQ)"]
        A4["OrderTimeoutJobHandler (XXL-JOB)"]
    end

    subgraph 契约层["2. client（打包给上游微服务）"]
        C1["OrderServiceI / OrderCreateCmd / OrderCO / OrderCreatedEvent"]
    end

    subgraph 应用层["3. app（编排 + 事务 + CQRS）"]
        B1["OrderServiceImpl (@CatchAndLog 路由)"]
        B2["OrderCreateCmdExe (写：@Transactional 编排)"]
        B3["OrderDetailQryExe (读：CQRS 读直通)"]
    end

    subgraph 领域层["4. domain（纯业务核心）"]
        D1["Order / Money / PricingDomainService / DiscountRule"]
        D2["OrderGateway / InventoryGateway / ProductGateway (纯接口)"]
    end

    subgraph 基建层["5. infrastructure（DB + RPC + MQ）"]
        E1["OrderGatewayImpl -> MySQL + Redis"]
        E2["InventoryGatewayImpl -> Dubbo/Feign 调库存服务"]
        E3["OrderEventPublisherImpl -> RocketMQ 发延迟关单消息"]
    end

    A1 & A2 & A3 & A4 --> B1
    B1 --> B2 & B3
    B2 --> D1 & D2
    B3 -.->|"纯读直通"| E1
    E1 & E2 & E3 -->|"implements (依赖倒置)"| D2
```

#### 3）调用顺序、推荐观看顺序与写码顺序

前面 3.1 到 3.6 是按**请求进入系统的调用顺序**逐层介绍的。在实际开发里，区分下面三种顺序会让读代码和写代码顺手很多：

1. **运行时调用顺序（请求流向）**：
   `adapter` → `client（接口契约）` → `app（ServiceImpl → CmdExe）` → `domain（Entity / Gateway 接口）` → *(多态进入)* `infrastructure（GatewayImpl → DB / RPC / MQ）`
2. **初了解一个项目的推荐观看顺序（从核心向外看）**：
   > **`(先扫一眼 start 配置)` → `domain` → `infrastructure` → `adapter / client` → `app`**
   - **第 1 步看 `domain`**：先读核心实体（如 `UserProfile`、`Order`）、枚举、业务方法和 `Gateway` 接口，快速建立对业务概念的整体认识。
   - **第 2 步看 `infrastructure`**：看建表 DDL / `DO` 字段和 `GatewayImpl`（含 `rpc/` 目录），了解数据存储结构以及依赖了哪些外部微服务。
   - **第 3 步看 `adapter` 与 `client`**：看对外暴露了哪些 HTTP / RPC / MQ / Job 入口，以及 `Cmd` / `Qry` / `CO` / `Event` 出入参，掌握系统提供的功能清单。
   - **第 4 步看 `app`**：最后看 `CmdExe` / `QryExe` / `EventHandler`。此时领域对象、底层数据和入口契约都已熟悉，再看流程编排会非常顺畅。
   - *补充*：如果是排查某个具体线上 Bug 或修改单个接口，可以直接采用**单链路追踪法**，从对应的 `adapter` 入口顺着调用链往下查。
3. **接到新需求时的写码顺序（5 步流程）**：
   > **`client（定契约）` → `domain（建模型与纯内存单测）` → `infrastructure（补基建）` → `app（写编排）` → `adapter（接入口）`**

#### 4）两个实用的读码辅助

- **Service 接口与实现定位的 3 步判断**：
  1. 暴露给前端或上游微服务的完整业务用例 → **应用服务**（接口 `XxxServiceI` 放 `client`，实现 `XxxServiceImpl` + `CmdExe/QryExe` 放 `app`）。
  2. 需要访问 DB / Redis / OSS / MQ 或调用外部微服务 RPC → **领域网关**（接口 `XxxGateway` 放 `domain/gateway`，实现 `XxxGatewayImpl` 放 `infrastructure`；多表分页纯查询由 `QryExe` 直接调用 `Mapper`）。
  3. 跨多个实体协作的纯内存业务规则 → **领域服务 `XxxDomainService`**（直接放 `domain`；单实体内部规则直接写在 `Entity` 中）。

- **IDEA 阅读 DDD / RPC 源码的 4 个常用快捷键**：
  - **直接跳转到接口实现类**：`⌘ + ⌥ + B`（Win：`Ctrl + Alt + B`，Go to Implementation），查看 `Gateway` 时直接定位到 `GatewayImpl`。
  - **查看调用层级树**：`⌃ + ⌥ + H`（Win：`Ctrl + Alt + H`，Call Hierarchy），看清上下游完整调用链路。
  - **跨微服务查找 RPC**：`⌘ + ⇧ + F`（Win：`Ctrl + Shift + F`），Dubbo 可全局搜 `implements XxxServiceI`，Feign / HTTP 可全局搜 URL 路径。
  - **跳转后返回上一位置**：`⌘ + [` 后退 / `⌘ + ]` 前进（Win：`Ctrl + Alt + ←/→`）。

---

## 四、每个层转换对象的类后缀、含义与 `Convertor` 归层规范

### 4.1 为什么要按层区分对象？

如果只用一个 `Order` 类同时做数据库映射、接口入参和前端返回值，随着系统变大通常会遇到三个问题：
1. **字段暴露风险**：表里新增了 `cost_price`（成本价）、`deleted`（逻辑删除标记）、`creator_ip` 等内部字段时，容易随接口序列化返回给外部。
2. **变更扩散范围大**：底层分库分表或把 `address` 拆成 `province` / `city` / `detail` 时，所有消费该接口的前端和上游微服务都需要同步改动。
3. **注解与职责混杂**：同一个类上同时挂着 `@TableName`（ORM）、`@NotBlank`（入参校验）、`@JsonFormat`（展示格式）和业务方法，后期维护成本高。

按层拆分对象后，表结构变化被挡在 `infrastructure`，接口格式变化被挡在 `client` / `adapter`，领域模型可以保持清晰稳定。

### 4.2 COLA 核心对象后缀与大厂常见后缀对照

先看 **COLA 核心 7 类对象**：

| 后缀 | 全称 / 中文含义 | 所在层 | 职责说明 | `craftsman` / 电商示例 |
| :--- | :--- | :--- | :--- | :--- |
| **`Cmd`** | Command（写命令） | `client` | **写操作入参**（会改变状态或产生副作用：写库、写 Redis、锁库存、触发算分） | `ATAMetricAddCmd`、`OrderCreateCmd` |
| **`Qry`** | Query（查请求） | `client` | **读操作入参**（只读查询条件、分页参数） | `ATAMetricQry`、`OrderPageQry` |
| **`CO`** | Client Object（客户端对象） | `client` | **对外返回的数据视图**（也可嵌套在 `Cmd` 中携带业务数据） | `ATAMetricCO`、`OrderDetailCO` |
| **`DTO`** | Data Transfer Object（传输对象） | `client` | 广义跨层/跨服务传输对象；在 `cola-component-dto` 中 `Cmd`/`Qry`/`CO` 均继承自 `DTO` | `OrderDTO` |
| ***(无后缀)*** | `Entity`（领域实体） | `domain` | **带唯一 ID 与业务方法**的充血模型（直接使用业务名词） | `UserProfile`、`ATAMetricItem`、`Order` |
| **`VO`** | **注意语境区分（一词多义）** | 视语境而定 | ① **DDD 中 = `ValueObject`（值对象）**，放 `domain`（无 ID、不可变）；<br>② **传统 MVC 中 = `ViewObject`（视图对象）**，放 `adapter`（面向特定页面展示） | `Money`、`ShippingAddress`（domain）<br>与 `OrderWapVO`（adapter） |
| **`DO`** | Data Object（数据对象） | `infrastructure` | 与**数据库表字段**或**外部 RPC 原始报文**一一映射 | `MetricDO`、`BugMetricDO`、`OrderDO` |

> **方向区分**：`Cmd` 和 `Qry` 对应**别人调我**时传入的参数，放在我方的 `client` 层；**我调别人**（例如调用下游库存微服务锁库存）时使用的 `StockLockReq` 属于对方服务的契约，放在我方的 `infrastructure/gatewayimpl` 中封装调用。

不同公司和《阿里巴巴 Java 开发手册》中还会见到一些扩展后缀，大致对应关系如下：

| 常见扩展后缀 | 含义 | 对应 COLA 中的角色 |
| :--- | :--- | :--- |
| **`PO`** | Persistent Object（持久化对象） | 对应 COLA 的数据库 `DO` |
| **`BO`** | Business Object（业务对象） | 对应 COLA 的 `domain` 领域对象（`Entity`） |
| **`AO`** | Application Object（应用对象） | 对应 `adapter` / `app` 间的组合对象 |
| **`Req` / `Resp`** | Request / Response | 对应 RPC 或 HTTP 的 `Cmd`/`Qry` 与 `CO`/`Response` |
| **`Event`** | 领域事件（过去式命名） | `client/dto/domainevent/XxxEvent`（如 `OrderPaidEvent`） |
| **`Exe`** | Executor（用例执行器） | `app/command/XxxCmdExe`、`XxxQryExe` |
| **`Gateway` / `Repository`** | 领域网关 / 仓储 | `Gateway` 覆盖 DB、RPC、MQ 等外部交互；`Repository` 侧重聚合根持久化 |

### 4.3 同一个“电商订单”穿越五层的流转过程

```mermaid
flowchart LR
    Web["前端 JSON"] -->|"反序列化"| Cmd["OrderCreateCmd<br/>(client · 写入参)"]
    Cmd -->|"组装"| Entity["Order + Money<br/>(domain · 充血实体+值对象)"]
    Entity -->|"Convertor"| DO["OrderDO<br/>(infra · 表字段映射)"]
    DO -->|"MyBatis"| DB[("MySQL<br/>t_order")]
    DB -->|"查询"| DO2["OrderDO<br/>(infra)"]
    DO2 -->|"转换"| CO["OrderCO<br/>(client · 对外视图)"]
    CO -->|"包装"| Resp["SingleResponse(OrderCO)"]
```

读代码时可以这样快速定位：看到 `DO` 说明正在操作数据库或外部 RPC 报文；看到 `Cmd` / `Qry` / `CO` 说明处于对外契约边界；看到没有后缀的纯业务名词（`Order`、`UserProfile`）说明已经进入 `domain` 层。

### 4.4 `Convertor` / `Assembler` 放在哪一层？

我之前在这里卡过一次：`CO` 是返回给前端的视图对象，为什么把 `Order (Entity)` 转成 `OrderDetailCO` 的 `OrderAssembler` 通常放在 `app`，怎么放到 `adapter` 或 `client` 就不合适？

从模块依赖和契约角度看就很清楚：
1. `client` 保持零内部依赖，无法引入 `domain` 的 `Order`；
2. `client` 里定义的 `OrderServiceI.getOrderDetail(qry)` 返回值本身就是 `SingleResponse<OrderDetailCO>`。由 `app` 在实现该方法时完成 `Order → OrderDetailCO` 拼装，可以让 HTTP、小程序、Dubbo RPC 多个入口直接复用同一份 `OrderDetailCO`，同时把内部实体封装在内层。

可以记住这条通用的归层规律：**哪个层同时依赖转换的双方（依赖箭头的起点层），转换器就放在哪个层。**（`Convertor` 和 `Assembler` 都是对象转换类，命名随团队约定即可。）

| 转换双方 | 推荐所在层 | 依据（模块依赖方向） |
| :--- | :--- | :--- |
| **`DO ↔ Entity`** | **`infrastructure/convertor`** | 只有 `infra` 同时依赖 `DO` 与 `domain` 的 `Entity`（如 `MetricConvertor`） |
| **`DO ↔ CO`**（CQRS 读直通） | **`infrastructure`** 或 **`app`（`QryExe`）** | 两者都能同时访问 `DO` 与 `client` 的 `CO` |
| **`Entity ↔ CO / Cmd`** | **`app/assembler`**<br>*(注：`craftsman` 因为 `infra` 同时依赖 `domain` 和 `client`，将 `UserProfileConvertor` 统一放在了 `infra/convertor`，团队内保持一致即可)* | `app` 同时依赖 `domain` 和 `client`，对外直接输出 `CO` |
| **`CO ↔ 某端专属 VO`** | **`adapter`** | 例如老版本 H5 需要定制展示字段，`adapter` 只接触 `CO` |

**转换实现方式建议**：
- 优先使用**手写静态 `Convertor` 方法**（直观、编译期检查字段）或 **MapStruct**（编译期生成代码、性能好、字段改名会直接提示）；
- `BeanUtils.copyProperties` 适合字段简单、演示性质的代码（`craftsman` 中有用到），生产环境复杂对象建议改用手写或 MapStruct，避免反射开销及同名不同类型导致的字段遗漏。

---

## 五、配套练习：自制 COLA / DDD 互动闯关测试 HTML

### 5.1 制作缘起

最开始我整理了一份很长的 COLA 学习笔记，阅读时觉得每句话都讲得通，合上文档自己写代码时却还是容易犹豫：这个 `Handler` 归哪层？这个校验放 `app` 还是 `domain`？这个 `Gateway` 谁实现谁？

为了检验自己到底有没有真懂，我做了一个**单文件离线互动闯关网页（`cola-ddd-trainer.html`）**。刷第一版时发现题目代码块标题里带着 `XxxDO`、`XxxDTO`，选项里也带线索词，容易凭类名猜对。于是又做了两轮优化：
1. **题目脱敏**：隐藏类名后缀和选项里的提示词，把部分单选题改成独立匹配题，让判断依据回到注解、字段含义和方法体本身；
2. **结合错题扩充题库**：首刷前 40 题我掌握了 32 题（80% 正确率，第 3 关依赖箭头 5/5、第 7 关综合沙盘 6/6 全对，错了 8 题）。结合这 8 道错题以及学习过程中整理的 **12 个高频薄弱点（`#01~#12`）**，最终扩充到了现在的 **10 关共 68 题**。

### 5.2 主要功能

- **单文件离线运行**：零后端依赖，下载后用浏览器直接打开即可做题。
- **双模式切换**：
  - **闯关学习模式**（适合首刷）：每关先展示前置知识卡片和电商对照示例，再做对应练习；
  - **闭卷测验模式**（适合复盘）：隐藏提示卡片，完成后生成能力诊断得分条，定位薄弱环节。
- **五层固定配色**：`adapter` 蓝、`client` 紫、`app` 青、`domain` 琥珀金、`infrastructure` 灰绿，辅助建立分层记忆。
- **逐题详细解析**：每道题提交后会展开 5 部分内容：
  1. 为什么归属该层 / 该写法（职责与底层逻辑）；
  2. 其余干扰项的排雷说明（放错后在编译、维护或联调阶段会出现的问题）；
  3. 电商真实场景代码示例（包路径 + 精简 Java 片段）；
  4. COLA 仓库源码对照；
  5. 简短记忆口诀。
- **进度与错题管理**：基于 `localStorage` 自动保存进度，支持错题本一键重刷，并支持一键导出错题与能力诊断 Markdown 报告（方便后续继续喂给 AI 出变式题巩固）。

### 5.3 10 个关卡概览（共 68 题）

| 关卡 | 关卡主题 | 题量 | 练习重点 |
| :---: | :--- | :---: | :--- |
| **第 1 关** | 识类辨形：区分常见对象 | 6 题 | 脱敏识别 `Cmd` / `Qry` / `CO` / `Entity` / `VO` / `DO` |
| **第 2 关** | 五层能力地图：职责与边界 | 6 题 | 10 卡片归位、跨层代码排错、`client` 与 `adapter` 辨析 |
| **第 3 关** | 五层依赖箭头与依赖倒置 | 5 题 | 箭头合法性诊断、需求变更影响范围推演、倒置原理 |
| **第 4 关** | `app` 层深潜与常见工程包 | 7 题 | `handler` / `exception` / `ErrorCode` / `convertor` / `factory` / 校验拆层 |
| **第 5 关** | 理清各类 Service 定位 | 5 题 | “接口层 + 实现层”双选配对、挪层影响分析 |
| **第 6 关** | 充血模型实战改造 | 5 题 | MVC 代码逐行拆分、真/假/错充血对比、代码补全 |
| **第 7 关** | 综合实战沙盘 | 6 题 | 电商满减下单全链路拆解、`craftsman` 新增指标规划 |
| **第 8 关** | 薄弱点与 8 道错题靶向强化（`#01~#12`） | 18 题 | 错题变式专攻、规则链 4 件套闭环代码填空 |
| **第 9 关** | COLA / DDD 全量工程包图鉴 | 5 题 | 各层同名易混包（`rpc` / `exception` / `handler` / `event`）精准归位 |
| **第 10 关** | 需求维度全栈编码实战 | 5 题 | HTTP 下单、XXL-JOB 关单、RPC 发布、MQ 异步加积分、`craftsman` 实战 |

### 5.4 首刷时最容易踩的 5 个点

分享 5 个我自己首刷时最容易出错的地方，方便提前对照：
1. **脱敏后分辨 `Entity`、`CO`、`DO`**：重点看特征——带 ORM 注解或审计列的多为 `DO`，纯扁平展示字段的多为 `CO`，包含状态流转或计算方法的多为 `Entity`。
2. **易扩展的营销规则归属**：像“满 200 减 30”这类未来会持续扩展的规则，归属 **`domain`**（用策略或规则链管理）。
3. **双向接口与实现配对**：别人调我用 `client` 接口 + `app` 实现；我调外部微信支付或库存 API 用 `domain` 的 `Gateway` 接口 + `infrastructure` 的 `GatewayImpl` 实现。
4. **保持适度设计**：单实体自检（如商品是否可售）直接写在 `Entity` 里，多表分页报表直接用 CQRS 读直通放在 `app`（`QryExe`），按需抽象接口。
5. **充血拆分边界**：前面查库判空、后面落库和发事件留在 `CmdExe`，中间的状态校验与字段变更放进 `Entity`。

### 5.5 体验链接与预览

> - **在线体验地址（GitHub Pages）**：`[待替换：上传后填入在线访问链接]`
> - **单文件 HTML 下载（GitHub 仓库）**：`[待替换：上传后填入 cola-ddd-trainer.html 仓库链接]`
>
> **页面预览截图**：
> - `<!-- [待插图 1] 闯关首页与五层配色卡片 -->`
> - `<!-- [待插图 2] 脱敏代码辨析题与 5 部分解析展开效果 -->`
> - `<!-- [待插图 3] 错题本 / 能力诊断 Markdown 导出界面 -->`

---

## 六、如何让 AI 编码遵循当前项目架构与风格：`project-style-guard` Skill

自己把基础和分层理顺之后，就能用规范去指导 AI 写代码：先让 AI 梳理出当前项目的真实架构与编码风格，沉淀到根目录的 `AGENTS.md`，之后每次实现需求时都以这份文档和现有标杆类为准，这样人对代码结构就能保持清晰的掌控力。

### 6.1 为什么要给 AI 配一份项目架构规范？

当直接要求 AI“新增一个开源贡献指标接口”时，如果缺少仓库约定上下文，AI 往往会按通用习惯生成代码：
- 把校验、算分和落库集中写进 `Controller` 或 `ServiceImpl`；
- 在 `domain` 实体里直接注入 `MetricMapper` 或 `RestTemplate`；
- 混用命名后缀（仓库本来用 `Cmd`/`CO`/`DO`，新代码却出现 `Request`/`VO`/`PO`）；
- 顺手改动了无关的旧代码。

第 2 章提到 COLA v5 官方 README 引入了 **Harness 工程**的概念。COLA 本身分层清晰、命名统一、单测轻量，非常适合配合规范文档和自动化检查来约束 AI 的产出。

### 6.2 核心工作流：先梳理沉淀风格，再依规持续编码

基于这个思路，我在当前项目下整理了一套通用的 **`project-style-guard` Skill**（内置 COLA / DDD 检查表，同时也适用于 Spring MVC、Go、TypeScript 等各类仓库），包含三个循环配合的模式：

```mermaid
flowchart LR
    A["接手项目 / 缺少规范"] --> B["Mode A：风格沉淀<br/>扫描构建文件 + 典型读写链路"]
    B --> C["提炼 7 项隐性约定<br/>绑定真实标杆类路径"]
    C --> D["人工确认并落盘<br/>AGENTS.md（项目宪法）"]
    D --> E["Mode B：依规编码<br/>读 AGENTS.md + 对照标杆类<br/>按 5 步 SOP 落码"]
    E --> F["硬护栏验收<br/>Maven 编译 + 单测 + ArchUnit"]
    F --> G["Mode C：规范体检<br/>Review diff / 发现漂移"]
    G -.->|"新约定增量回写"| D
```

其中两个核心文件的分工很明确：
- **`AGENTS.md`（跨工具通用的项目规范文件）**：放在仓库根目录，AI 每次会话都会读取。内容聚焦在“项目结构、真实模块依赖、分层边界和标杆类路径”。建议控制在 **80~150 行**，保持精炼便于模型准确遵循。
- **`SKILL.md`（按需触发的执行流程包）**：定义具体任务的执行步骤与完成标准，并把专项检查表和模板放在 `references/` 目录下按需加载，节省常驻上下文。

### 6.3 `project-style-guard` 目录结构与用法

整个 Skill 是一个独立文件夹，结构如下：

```text
project-style-guard/
├── README.md                          # 安装与 3 种模式使用说明
├── SKILL.md                           # 核心入口（Mode A 风格沉淀 / Mode B 依规编码 / Mode C 规范体检）
└── references/
    ├── agents-md-template.md          # 供 Mode A 参考的 AGENTS.md 精炼模板（≤150 行）
    └── cola-ddd-checklist.md          # 供 Mode B/C 在 COLA/DDD 仓库按需加载的分层检查表
```

#### 1）三种模式说明

- **Mode A · 风格沉淀（基于源码实证扫描）**：
  1. 读取目录结构与所有 `pom.xml`（或 `go.mod` / `package.json`），整理真实的模块依赖矩阵；
  2. 抽样精读 **1 条典型写链路 + 1 条典型读链路**，提取 7 项约定（分层子包、对象后缀与 Convertor 归层、注入风格、校验与事务边界、异常与日志、RPC/MQ 封装、测试风格），每项绑定 1 个真实标杆文件路径；
  3. 参照 `references/agents-md-template.md` 生成或增量更新根目录 `AGENTS.md`；如仓库存在历史混用写法，记录主流推荐写法并标注例外，交由人工确认。
- **Mode B · 依规编码（对照标杆类施工）**：
  1. 读取 `AGENTS.md`；若是 COLA / DDD 仓库，按需加载 `references/cola-ddd-checklist.md`；
  2. 每个待修改的层先打开 **1 个同类标杆类**（如新增 `CmdExe` 前先看 `ATAMetricAddCmdExe`），保持包路径、注解、返回包装一致；
  3. 按 **`client → domain → infrastructure → app → adapter`** 顺序做最小范围改动；
  4. 完成自检并运行相关编译与单元测试。
- **Mode C · 规范体检（Review 与约定回流）**：
  - 对照 `AGENTS.md` 审查当前 `git diff`，区分“分层红线问题”与“风格对齐建议”。如果 Review 中确立了新的团队约定，可以顺手补 1~2 行到 `AGENTS.md` 中持续迭代。

#### 2）参考示例：`craftsman` 对应的精炼 `AGENTS.md` 片段

```markdown
# AGENTS.md · craftsman 架构与编码规范（示例片段）

## 1. 模块分层与真实依赖
| 模块 | 职责 | 允许依赖的内部模块 | 标杆类 |
| :--- | :--- | :--- | :--- |
| `craftsman-adapter` | 外部入口 | `craftsman-app` | `web/MetricsController.java` |
| `craftsman-client` | 静态契约（打 jar） | 无 | `api/MetricsServiceI.java` |
| `craftsman-app` | 用例编排 | `craftsman-client`, `craftsman-infrastructure` | `command/RefreshScoreCmdExe.java` |
| `craftsman-domain` | 纯业务核心 | 无 | `domain/user/UserProfile.java` |
| `craftsman-infrastructure` | 基建与防腐 | `craftsman-domain`, `craftsman-client` | `gatewayimpl/MetricGatewayImpl.java` |
| `start` | 启动与配置 | `craftsman-adapter` | `Application.java` |

> 说明：`app` 依赖 `infrastructure` 用于 CQRS 读直通（标杆：`ATAMetricQryExe.java`）；写操作 `CmdExe` 统一通过 `domain/gateway` 接口访问存储与外部 RPC。

## 2. 编码惯例
- 门面 `XxxServiceImpl` 挂 `@CatchAndLog`，方法体转发给 `XxxCmdExe` / `XxxQryExe`。
- 写命令入参 `XxxCmd`、读入参 `XxxQry`、出参 `XxxCO`、领域事件 `XxxEvent`（过去式命名）统一放 `craftsman-client`。
- `domain` 保持纯内存与独立，仅依赖轻量基础包。
- 业务规则校验失败抛 `BizException`（或用 COLA `Assert`）；核心算分逻辑配无 Spring 单测（标杆：`ATAMetricTest.java`）。

## 3. 交付前自查
- [ ] 已对照同层标杆类的包路径、注解与命名后缀
- [ ] `domain` 与 `client` 保持零内部模块依赖
- [ ] 外部接入注解（`@PostMapping` 等）留在 `adapter`
```

#### 3）安装与触发方式

将整个 `project-style-guard/` 文件夹复制到对应 AI 编程工具的 Skills 目录即可：
- **项目级（团队共享）**：`<your-repo>/.agents/skills/project-style-guard/`（Claude Code 放 `.claude/skills/`）
- **全局级（所有仓库可用）**：`~/.gemini/config/skills/`、`~/.agents/skills/` 或 `~/.claude/skills/`

常见触发说法：
- **首次接入仓库**：“用 `project-style-guard` 梳理当前项目的架构和编码风格，沉淀到 `AGENTS.md`。”
- **开发新需求**：“遵循 `AGENTS.md` 和 `project-style-guard`，在 `craftsman` 里新增一个开源贡献指标（`OpenSourceMetric`）的录入与查询接口。”
- **提交前自查**：“用 `project-style-guard` 检查当前 `git diff` 是否符合项目分层与风格规范。”

> - **`project-style-guard` Skill 完整版下载（GitHub 仓库）**：`[待替换：上传后填入 project-style-guard 仓库链接]`

### 6.4 配合“硬护栏”做确定性校验

`AGENTS.md` 和 `SKILL.md` 属于提示词层面的软约束。为了进一步保证稳定性，可以在工程里叠加确定性的硬护栏：

1. **Maven 多模块物理隔离**：像 `craftsman` 这样拆分子模块后，`craftsman-domain/pom.xml` 本身只含轻量依赖，跨层引入框架类会在编译期直接报错。
2. **ArchUnit 架构守护单测**：针对单模块按 package 分层的项目，可以把 COLA 分层规则写成 JUnit 单测纳入 CI：
   ```java
   @Test
   public void protect_cola_layered_arch() {
       JavaClasses classes = new ClassFileImporter()
               .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
               .importPackages("com.shop.order");

       layeredArchitecture()
               .consideringOnlyDependenciesInLayers()
               .layer("adapter").definedBy("..adapter..")
               .layer("app").definedBy("..app..")
               .layer("domain").definedBy("..domain..")
               .layer("infrastructure").definedBy("..infrastructure..")
               .whereLayer("adapter").mayNotBeAccessedByAnyLayer()
               .whereLayer("domain").mayOnlyBeAccessedByLayers("app", "infrastructure")
               .check(classes);
   }
   ```
3. **自动测试反馈闭环**：每次改完代码后运行 `mvn test`，通过明确的编译和测试结果校验架构与逻辑是否正确。

---

## 七、写在最后与后续学习路线

简单总结全文的 3 个重点：
1. 架构选择跟着业务复杂度走：简单 CRUD 用 MVC 高效交付，复杂核心业务再引入 DDD / COLA。
2. COLA 分层的核心在于保持 `domain` 独立，并用依赖倒置（`Gateway` 接口与防腐层）隔离外部变化。
3. 自己先理清架构原理，再通过 `AGENTS.md`、`SKILL.md` 和自动化测试配合 AI 编程，开发体验会踏实很多。

### 后续练习建议

1. 拉取 `alibaba/COLA`，跑通并精读 `craftsman` 的写链路（`ATAMetricAddCmdExe`）、RPC + 算分链路（`RefreshScoreCmdExe`）和读直通链路（`ATAMetricQryExe`），再动手新增一个“开源项目贡献指标（`OpenSourceMetric`）”走完五层。
2. 用第 5 章的 10 关 68 题离线 HTML 检查自己的概念盲区。
3. 过渡到包含 Nacos、Dubbo/Feign、RocketMQ、XXL-JOB 的完整微服务项目，并尝试把这套分层思维迁移到 Go 和 Agent 项目中（后续也会在主页继续分享相关学习笔记）。

文章里如果有理解偏差或表述不够严谨的地方，欢迎在评论区批评指正，也欢迎交流大家在实际项目里用的架构风格。

---

### 参考资料

- Alibaba COLA 官方 GitHub 仓库：https://github.com/alibaba/COLA
- 张建飞（Frank / `significantfrank`）CSDN 专栏（COLA 4.0 / 5.0 架构演进系列文章）及《代码精进之路》《程序员的底层思维》
- 美团技术团队技术博客：领域驱动设计（DDD）在互联网业务系统中的实践系列
- 《阿里巴巴 Java 开发手册》分层领域模型规约
