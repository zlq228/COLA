# 🥤 COLA / DDD 互动闯关学习与测试 HTML 设计方案（v2.0 完整版）

> **配套指南**：[COLA-DDD-保姆级学习指南.md](./COLA-DDD-保姆级学习指南.md)  
> **目标产物**：单文件离线互动网页 `cola-ddd-trainer.html`（待方案拍板后生成）  
> **设计宗旨**：专为“看懂文档但一写代码就不知道类放哪、层怎么调、包怎么分”的开发者打造，坚持**由浅入深、每一关与每一题都讲清“为什么是 XX / 为什么不是 XXX” + 给出电商真实落地代码示例**。

---

## 一、核心痛点诊断：为什么“看文档懂，自己写就懵”？

从传统三层 MVC（贫血模型 + 面向过程）转向 COLA / DDD（充血模型 + 依赖倒置 + 六边形分层），新手通常卡在 7 个具体断层上：

1. **对象“脸盲症”**：分不清具体代码里的类到底是 `Cmd`、`Qry`、`CO/DTO`、`Entity`、`ValueObject` 还是 `DO`。
2. **五层边界模糊**：混淆 `client` vs `adapter` vs `app` vs `domain` vs `infrastructure` 各自的能力范围与越界红线。
3. **依赖箭头死记硬背**：不明白为什么 `infrastructure → domain` 反向依赖、为什么 `client` 和 `domain` 必须保持纯净。
4. **`app` 层与真实工程包看不懂**：不清楚 `app` 层里 `ServiceImpl`、`CmdExe`、`QryExe`、`event/handler` 各自怎么配合；看到 `handler`、`exception`、`ErrorCode`、`convertor`、`config`、`factory` 这些真实工程包就懵，不知道为什么它们散落在不同层。
5. **“Service 迷局”**：Java 里什么都叫 `Service`，导致分不清应用服务、领域服务、Gateway 网关、基础设施服务的**接口该放哪层、实现该放哪层**。
6. **充血模型“听懂但写不出”**：习惯在 `Service` 里 `get` 属性做 `if-else` 再 `set` 回去，不知道如何把逻辑搬回实体、什么时候该抽成 `DomainService`。
7. **面对完整需求无从下手**：拿到一个电商业务需求，不知道先建哪个模块、要写哪些类、包怎么放、方法之间如何连成完整调用链路。

---

## 二、HTML 整体体验与“统一深解析”硬性规范

### 2.1 产品形态与交互机制
- **零依赖离线单文件 HTML**：直接放在仓库根目录（`cola-ddd-trainer.html`），双击浏览器打开即用，无需后端服务。
- **双模式自由切换**：
  1. **📖 闯关学习模式（推荐首刷）**：每关开始前展示一张**“核心心法卡片 + 可视化图解 + 电商对照示例”**，随后做本关靶向练习；提交答案后立即展开深度解析。
  2. **📝 闭卷测验模式（二刷检验）**：隐藏心法提示，完成全部关卡后生成 **7 维能力诊断雷达图/得分条**，精准指出哪一块薄弱、应回看哪一关与哪段源码。
- **视觉分层编码（建立空间记忆）**：全站所有代码卡、架构图、槽位统一 5 层配色：
  - `adapter`（入口适配层）：蓝色
  - `client`（对外契约层）：紫色
  - `app`（应用编排层）：青色
  - `domain`（核心领域层）：琥珀金（核心皇冠）
  - `infrastructure`（基础设施层）：灰绿色
- **学习辅助功能**：`localStorage` 自动保存答题进度、得分记录、**专属错题本（一键重刷错题）**、代码语法高亮。

### 2.2 每一关、每一题的“5 件套深度解析”硬性标准
**杜绝“只给个正确答案就结束”！** HTML 中每一道题提交后、每一个心法知识点，都必须完整呈现以下 5 个模块：

| 解析模块 | 必须讲透的内容 |
| :--- | :--- |
| **1. ✅ 为什么是 XX（本质原因）** | 从架构职责、变更频率、打包边界、面向对象内聚等底层逻辑讲清楚“为什么必须放这里/这样写”。 |
| **2. ❌ 为什么不是 XXX（常见误区逐一排雷）** | 针对每个干扰选项（尤其是新手最容易错选的 2~3 个层或写法），逐一说明**如果放错了，会在编译、测试、维护或微服务联调时引发什么具体事故**。 |
| **3. 🛒 电商真实落地示例** | 给出具体电商业务需求（如“下单核销优惠券”、“库存 RPC 扣减”、“支付成功回调”、“超时未付关单”、“商品详情查询”）中**真实的包路径 + 精简可懂的 Java 代码片段**。 |
| **4. 📂 本仓库真实源码对照** | 指出当前 `COLA` 仓库中 `craftsman` 或 `charge` 对应的真实文件路径与类名，学完可立刻去 IDEA 对照。 |
| **5. 🧠 一句话判断口诀** | 浓缩成写代码时 3 秒能用上的决策口诀。 |

---

## 三、7 大闯关课程与题库蓝图（由浅到深，约 40 道互动题）

---

### 🔰 第 1 关：识类辨形 —— 彻底治好“对象脸盲症”（6 题）

#### 本关前置心法卡（含电商“订单”6 种对象同屏对比）
用同一个电商“订单”概念，一次性对比 6 种长得像但使命完全不同的类：
- `OrderCreateCmd`（写命令入参，在 `client/dto`）
- `OrderListQry`（读查询入参，在 `client/dto`）
- `OrderCO` / `OrderDTO`（对外返回视图，在 `client/dto/clientobject`）
- `Order`（领域实体，在 `domain/order`，带 `cancel()`、`pay()`、`calculatePayAmount()` 等充血行为）
- `Money` / `Address`（值对象，在 `domain/order`，无唯一 ID、不可变、自带金额运算/格式校验）
- `OrderDO`（数据对象，在 `infrastructure/gatewayimpl/database/dataobject`，与 `t_order` 表字段一一对应）

#### 互动题型设计
1. **双类左右对照辨析（2 题）**：并排展示真实代码片段（如 `Account` vs `ChargeRecordDto`、`UserProfile` vs `UserProfileDO`），让你分辨各自类型并选出最关键的识别依据。
2. **去类名“盲猜身份”（2 题）**：将类名隐藏为 `ClassA` / `ClassB`，只看里面的 `@TableName` / `@NotNull` / 业务方法 / 扁平展示字段，判断其真实身份（避免只会看类名后缀）。
3. **实体 vs 值对象专项辨析（1 题）**：对比电商里的 `Order`（实体）与 `Money` / `ShippingAddress`（值对象），讲清“为什么 `Money` 不需要 ID 且建议不可变，而 `Order` 必须有 `orderId`”。
4. **反例纠错（1 题）**：问“为什么不能直接把 `OrderDO` 从 Controller 返回给前端？”（详细解析字段泄露、改表结构牵连前端、无法封装计算字段等真实事故）。

---

### 🏛️ 第 2 关：五层能力地图 —— 划清每层的“白名单”与“红线”（6 题）

#### 本关前置心法卡（直击 `client` vs `adapter` vs `app` vs `domain` vs `infrastructure` 混淆）
用“电商平台接单做菜”建立直觉，并列出每层的**能力白名单 ✅** 与 **禁区红线 ❌**：

| 层级 | 一句话角色 | 能力白名单 ✅ | 绝对禁区 ❌ | 电商实际例子 |
| :--- | :--- | :--- | :--- | :--- |
| **`client`** | 对外菜单与契约（打 jar 给上游引） | `XxxServiceI`、`Cmd`、`Qry`、`CO`、`DomainEvent`、对外 `ErrorCode` | 绝不能放业务逻辑、Mapper、DO、Controller | `order-client` 打包给购物车/营销微服务引入调 Dubbo |
| **`adapter`** | 所有外部流量入口 | HTTP `Controller`、Mobile/Wap 适配、RPC Provider、MQ `Consumer`、XXL-JOB `JobHandler` | 绝不写业务 `if-else`、不直接调 `Mapper`/DB | `OrderController`、`PaySuccessMqConsumer`、`OrderTimeoutJob` |
| **`app`** | 应用编排 / 包工头 | `ServiceImpl` 路由、`CmdExe`/`QryExe` 编排、事务 `@Transactional`、`event/handler`、`@CatchAndLog` | 绝不堆砌核心业务算法（如满减算价规则）、不裸写 SQL | `OrderCreateCmdExe` 串联：查商品→算价→锁库存→落库→发事件 |
| **`domain`** | 核心业务大脑（国王） | 充血 `Entity`、值对象 `VO`、`DomainService`、`Gateway` 接口、`Factory`、规则/策略 | 绝不依赖 MyBatis/MySQL/Redis/HTTP/Dubbo/Spring Web | `Order.cancel()`、`PriceRule`、`InventoryGateway` 接口 |
| **`infrastructure`** | 脏活累活 / 外部设施 | `GatewayImpl`、DB `Mapper`/`DO`、外部 RPC Client/防腐层、`Convertor`、MQ 发送器、`Config` | 绝不写核心业务规则决策（只做数据存取、格式翻译、技术兜底） | `InventoryGatewayImpl` 调库存 Feign 接口并把库存报文翻译成领域模型 |

#### 互动题型设计
1. **10 卡片精准归位（交互投放，2 题）**：把 10 个电商与 `craftsman` 真实类投入 5 层槽位（涵盖 `Controller`、`MqConsumer`、`XxlJob`、`ServiceI`、`CmdExe`、`QryExe`、`Gateway`、`GatewayImpl`、`Convertor`、`DomainEvent`）。
2. **代码越界捉虫（3 题）**：给出 3 段典型“跨层污染”代码（① `Controller` 里直接判断库存和算折扣；② `domain` 的 `Order` 实体里 `@Autowired RestTemplate` 调风控；③ `client` 的 `OrderCreateCmd` 里直接嵌套了数据库 `OrderDO`），选出违规原因与修复方式。
3. **易混双雄对比（1 题）**：专门辨析 **`client` vs `adapter`**（为什么都在“最外面”，但一个是对外静态契约 jar，一个是运行时的流量接入点）。

---

### 🧭 第 3 关：五层依赖箭头与依赖倒置 —— 懂因果，不再死背图（5 题）

#### 本关前置心法卡（交互式可点击依赖图 + 真实 `pom.xml` 对照）
- **交互依赖图**：点击图中任意一条箭头，右侧弹出**“为什么是这个方向？如果箭头画反会发生什么灾难？”**。
- **3 条工程铁律**：
  1. **`client` 独立不依赖业务实现**：否则外部调用方引你一个 RPC 接口 jar，会被迫引入你的 MySQL 驱动、MyBatis 和领域内部类。
  2. **`domain` 谁都不依赖**：核心业务逻辑寿命最长，技术框架（Spring/MyBatis/Dubbo/HTTP）迭代最快，稳定的不能依赖易变的。
  3. **`infrastructure ──► domain`（依赖倒置 DIP）**：由 `domain` 定义“我需要什么能力”（如 `InventoryGateway.lockStock(...)`），`infrastructure` 去实现它（用 Dubbo、OpenFeign 还是 HTTP 随便换）。
- **实事求是讲清理论图 vs COLA 真实 `pom.xml` 的细微差异**：
  - 展示本仓库 `craftsman` 的真实 Maven 依赖链：`start → adapter → app → {client, infrastructure}`，`infrastructure → {domain, client}`。
  - 重点解释**为什么 `craftsman-app` 会依赖 `craftsman-infrastructure`**：因为 COLA 推行务实的 **CQRS 读直通**（`ATAMetricQryExe` 直接注入 `MetricMapper` 查库返回 `CO`），同时 `start` 通过依赖传递把实现类装进 Spring 容器。

#### 互动题型设计
1. **依赖箭头合法性诊断（2 题）**：判断 6 条模块箭头（如 `domain → infrastructure`、`infrastructure → domain`、`client → domain`、`adapter → infrastructure`、`app → domain`、`adapter → app`）哪些合法、哪些违规，并解析编译期/运行期后果。
2. **电商变更“爆炸半径”推演（2 题）**：
   - 场景 A：下游“库存微服务”从 OpenFeign HTTP 迁移为 Dubbo，且返回字段 `remainQty` 改名为 `availableStock` → 哪些层必须改？哪些层**一行代码不改**？
   - 场景 B：产品要求同一个“创建订单”功能，除了现有 App HTTP 入口外，再新增一个“外部合作方 MQ 异步下单”入口 → 哪些层新增代码？哪些层直接复用？
3. **倒置原理溯源（1 题）**：为什么把 `InventoryGateway` 接口放在 `domain` 而不是放在 `infrastructure`？（彻底讲透“接口所有权归调用方”原则）。

---

### 📦 第 4 关：`app` 层深潜 & 真实工程“神秘包”全解（全新重磅关，7 题）

> **专门补齐你提到的 `app` 层细节，以及实际大厂项目里让人眼花缭乱的 `handler`、`exception`、`ErrorCode`、`convertor`、`config`、`factory`、`event` 等包！**

#### 本关前置心法卡（4 大实战专题）

1. **专题 A：`app` 层到底怎么干活？（解剖一个标准电商 `order-app`）**
   - **外观门面 `OrderServiceImpl`**（在 `app/service` 或 `app/order`）：实现 `client` 的 `OrderServiceI`，挂 `@CatchAndLog` 统一打日志和异常转 `Response`，本身**不写逻辑**，只把请求分发给对应的 `CmdExe` / `QryExe`（彻底告别 2000 行的上帝 `ServiceImpl`）。
   - **写命令执行器 `OrderCreateCmdExe`**（在 `app/command` 或 `app/executor`）：真正的**“流程编排导演”**，标准 5 拍戏：
     `① 前置校验/上下文检查 → ② 调 Gateway 加载领域对象 → ③ 调用 Entity / DomainService 执行核心业务规则 → ④ 调 Gateway 持久化（配合 @Transactional 控事务边界） → ⑤ 发布领域事件`。
   - **读查询执行器 `OrderDetailQryExe`**（在 `app/command/query`）：CQRS 读直通，直接调 `Mapper` 查多表/分页转 `CO`，不强行绕 `domain` 拖慢性能。
   - **关键区分：参数校验放哪？事务 `@Transactional` 放哪？**
     - 格式校验（非空、长度、手机号正则）→ `Cmd` 上加 `@NotNull` / `adapter` 或 `app` 入口拦截；
     - 业务规则校验（余额不足、优惠券已过期、订单已发货不能取消）→ **`domain` 实体/领域服务里**；
     - 数据库事务 `@Transactional` → 放在 **`app` 层的 `CmdExe` 方法上**（绝不放在 `domain` 里污染纯净性，也不放在 `Controller` 里拉长事务）。

2. **专题 B：`handler` 包迷宫彻底理清（3 种常见 Handler / Consumer 别再混！）**
   | 类名 / 常见包位置 | 所在层 | 真正职责 | 电商真实示例 | 为什么放这里 / 不放别处 |
   | :--- | :--- | :--- | :--- | :--- |
   | **`event/handler/XxxEventHandler`**（如 `craftsman` 的 `MetricItemCreatedHandler`） | **`app`** | **领域事件处理器**：响应本系统/领域发出的领域事件，编排后续用例（如调用另一个 `Service` 或 `CmdExe`） | `OrderPaidEventHandler`：收到“订单已支付”领域事件后，编排触发“加积分 + 通知履约” | 它本身是在**编排应用用例**，需要调用 `Service`/`CmdExe`/`Gateway`，所以归 `app` 层！ |
   | **`mq/PaySuccessMqConsumer`**（RocketMQ / Kafka 监听类） | **`adapter`** | **外部消息流量入口**：反序列化 MQ 原始报文，翻译成内部 `Cmd`/`Event`，然后交给 `app` 层处理 | `PaySuccessMqConsumer` 监听支付中心发来的 RocketMQ 消息，转成 `OrderPayNotifyCmd` 调 `OrderServiceI` | MQ 监听本质上和 HTTP `Controller` 一样，是**外部中间件触发系统的入口**，属于 `adapter`！ |
   | **`job/OrderTimeoutJobHandler`**（XXL-JOB 定时任务） | **`adapter`** | **定时触发入口**：接 XXL-JOB 调度参数，分页捞取或触发 `app` 层关闭超时订单 | `OrderTimeoutJobHandler` 收到定时调度，调 `OrderServiceI.closeTimeoutOrders(cmd)` | 定时任务框架（XXL-JOB/Quartz）是易变的外部触发器，放 `adapter`；真正的关单编排在 `app`！ |

3. **专题 C：`exception` 包与 `ErrorCode` 到底放哪一层？（最容易看晕的真实差异！）**
   - **两类异常铁律（源自 `cola-component-exception`）**：
     - **`BizException`（业务异常）**：用户或业务规则可预期的失败（如“库存不足”、“优惠券未满 100 元”、“订单已取消”），**不打 ERROR 报警**，优雅转成失败 `Response` 告诉前端/调用方。
     - **`SysException`（系统异常）**：不可预期的技术故障（如 MySQL 断连、下游库存 RPC 超时、Redis 崩溃），**打 ERROR 触发告警**，必要时触发重试或熔断。
   - **各层怎么抛、怎么接？**
     - `domain` 层：校验业务规则不通过时，**直接抛 `BizException`**（如 `Assert.isTrue(balance.gte(cost), "余额不足")`）；
     - `infrastructure` 层：调外部 RPC 超时或 DB 异常时，包装/抛出 `SysException`（或按防腐语义转译）；
     - `app` 层：`ServiceImpl` 上挂 `@CatchAndLog` 自动拦截 `BizException`/`SysException`，统一记录日志并转换成 `Response.buildFailure(errCode, errMsg)`；
     - `adapter` 层：Web 全局 `@RestControllerAdvice` 兜底（防止参数校验失败或未知异常裸抛 500 堆栈给前端）。
   - **为什么 `ErrorCode` 在不同项目里位置不同？（直接对比本仓库两个真实位置！）**
     - **放 `client/dto/data/ErrorCode`**（如 `cola-archetype-web` 脚手架）：当**上游微服务调用方需要精确根据你的错误码做分支判断**（如 `ORDER_STOCK_NOT_ENOUGH`）时，错误码属于对外契约，放 `client` 最规范！
     - **放 `infrastructure/common/exception/ErrorCode` 或 `domain`**：内部自用错误码，不希望暴露给外部调用方时（如 `craftsman` 的写法）。*注意：如果 `domain` 需要使用错误码枚举，切忌让 `domain` 反向依赖 `infrastructure`，应放 `domain` 或公共 `client`/基础模块！*

4. **专题 D：其他高频“神秘包”一张表全搞定**
   - **`convertor` / `assembler`**：`DO ↔ Entity` 转换放 `infrastructure/convertor`（因为只有 `infra` 认识 `DO`）；`Cmd/CO ↔ Entity` 转换通常放 `app/assembler`（或 `craftsman` 集中放在 `infrastructure/convertor`）。
   - **`factory`**（`domain/.../factory`）：当 `new Order()` 很复杂（要组装订单项、计算初始总价、初始化默认状态）或按策略创建规则链（如 `charge` 的 `ChargeRuleFactory`）时，放 `domain`。
   - **`config`**（`infrastructure/config`）：MyBatis、Redis、RestClient（如 `charge` 的 `RestClientBean`）、配置中心（如 `DiamondConfig`）等纯技术 Bean 装配，一律放 `infrastructure`。
   - **`dto/domainevent` vs `common/event/DomainEventPublisher`**：事件**数据结构类**（`OrderCreatedEvent`）放 `client`（因为外部可能订阅）；事件的**发送器实现**（对接 RocketMQ/Spring Event）放 `infrastructure`（接口可抽象在 `domain`）。

#### 互动题型设计（7 题）
1. **`app` 层“导演职责”辨析（1 题）**：为什么 `OrderServiceImpl` 要把 8 个方法拆成 8 个 `XxxCmdExe/QryExe`，而不是全写在一个类里？事务 `@Transactional` 和 `@CatchAndLog` 分别该挂在哪里？
2. **校验归属判断（1 题）**：在电商“提交订单”中，给出 4 条校验规则（① `skuId` 不能为 null；② 购买数量必须 > 0；③ 该用户今日限购 2 件且已买 2 件；④ 订单已支付不能再次支付），逐一判断该放在 `Cmd/adapter`、`app` 还是 `domain`！
3. **`handler` 包精准定位（2 题）**：对比 `OrderPaidEventHandler`（领域事件处理）、`PaySuccessMqConsumer`（RocketMQ 监听）、`OrderTimeoutXxlJob`（定时关单），判断各自归属层，并回答“为什么不能把业务逻辑直接写在 `PaySuccessMqConsumer` 里？”。
4. **`exception` 与 `ErrorCode` 实战排雷（2 题）**：
   - 题目 A：给出电商 4 种异常场景（优惠券已过期、库存服务 Dubbo 调用超时、数据库唯一索引冲突重复下单、收货地址为空），判断该抛 `BizException` 还是 `SysException`，以及应由哪一层抛出、哪一层兜底捕获。
   - 题目 B：如果把 `OrderErrorCode` 放在 `infrastructure` 层，此时 `domain` 里的 `Order.cancel()` 想引用它，会发生什么问题？该如何正确放置？
5. **工程杂项包归位速答（1 题）**：一次性把 `OrderConvertor`（`DO↔Entity`）、`PromotionRuleFactory`、`RedisConfig`、`OrderCreatedEvent`、`DomainEventPublisher` 归位到正确的层和包中。

---

### 🧩 第 5 关：终结“Service 迷局” —— 接口放哪？实现放哪？（5 题）

#### 本关前置心法卡（“4 类 Service / 能力定位决策树”）
用一棵 3 步“是/否”决策树，让你看到任何业务能力，3 秒锁定**接口所在层 + 实现所在层**：
1. **它是暴露给外部/前端/其他微服务调用的完整业务用例吗？**
   → 是：**应用服务**｜接口 `XxxServiceI` 放 **`client`**，实现 `XxxServiceImpl` + `CmdExe/QryExe` 放 **`app`**。
2. **它需要碰数据库、Redis、文件系统、MQ 或调用外部微服务 RPC 吗？**
   → 是：**领域网关 / 基础设施能力**｜业务语义接口 `XxxGateway` 放 **`domain/gateway`**，技术实现 `XxxGatewayImpl` 放 **`infrastructure`**。（纯列表读查询特例：`QryExe` 可在 `app` 直调 `Mapper`）。
3. **它不碰任何外部存储/网络，且涉及“跨多个实体协作”的纯业务规则吗？**
   → 是：**领域服务 `XxxDomainService`**｜直接放 **`domain`**（单实体内部规则直接放 `Entity`，不要硬造 `DomainService`）。

#### 互动题型设计
1. **“接口层 + 实现层”双选配对题（3 题，共 6 个电商与 `charge` 场景）**：
   - 场景 1：暴露给“购物车服务”调用的下单能力 `OrderService`
   - 场景 2：同时校验“主叫账户”和“被叫账户”余额能否发起通话（`AccountDomainService`）
   - 场景 3：电商中“跨订单实体 + 用户会员等级 + 优惠券实体”计算最终折后价（`PricingDomainService`）
   - 场景 4：调用外部“风控微服务”查询用户是否命中黑名单（`RiskControlGateway`）
   - 场景 5：把订单快照上传到阿里云 OSS（`FileStorageGateway`）
   - 场景 6：运营后台导出/分页查询近 30 天订单宽表（CQRS `OrderPageQryExe`）
2. **“挪层灾难”思辨题（2 题）**：
   - 问：如果把 `AccountGatewayImpl` 塞进 `domain` 层，或者把 `AccountDomainService` 塞进 `infrastructure` 层，分别会破坏什么？

---

### 💉 第 6 关：充血模型手术室 —— 从“听懂概念”到“写得出来”（5 题）

#### 本关前置心法卡（电商“取消订单”贫血 vs 充血逐行对照）
- 左侧展示传统 MVC 贫血 `OrderService.cancelOrder()`（一堆 `if (order.getStatus() == ...)`、`order.setStatus(...)`、`order.setCancelTime(...)` 散落在 Service 里）；
- 右侧展示 COLA 充血版：`Order.cancel(reason)` 保护自身状态机不变式，`OrderCancelCmdExe` 只有干净的 4 行白话编排（查订单 → `order.cancel(reason)` → 存订单 → 调 `inventoryGateway.releaseStock()`）。
- 提炼 **“充血 3 步手术法”**：① 找连续 `get+if+set` 搬回实体 → ② 用业务动词替代裸 `setter` → ③ 单实体放 `Entity`，跨实体纯规则放 `DomainService`，I/O 与编排留 `CmdExe`。

#### 互动题型设计
1. **代码搬家手术台（2 题）**：给出带行号的传统 MVC 电商代码（如“核销优惠券”、“订单发货”），点击勾选“哪些行必须搬进实体类，哪些行必须留在 `CmdExe`”，逐行给出理由。
2. **三选一“真充血”鉴赏（2 题）**：对比 3 种改写方案：
   - A. 假充血（实体里只有 getter/setter，把 `if-else` 原样塞进 `OrderUtils` 静态工具类）
   - B. 错充血（在 `Order` 实体里 `@Autowired OrderMapper` 和 `InventoryFeignClient` 自己存库调 RPC）
   - C. 真充血（`Order` 封装状态流转校验与字段变更，纯内存可 0.1 秒单测，`CmdExe` 负责加载/落库/调外部 Gateway）
3. **代码补全实操（1 题）**：补全电商 `Coupon.use(Money orderAmount)` 方法与 `OrderCreateCmdExe.execute()` 中的关键代码空缺，亲手写出第一段规范充血代码。

---

### 🚀 第 7 关：终极实战沙盘 —— 完整需求拆解与调用链演练（2 套综合沙盘，共 6 个连环任务）

#### 本关前置心法卡（“拿到新需求写 COLA 代码” 5 步施工 SOP）
1. **Step 1 定契约（`client`）**：先定义 `XxxServiceI`、`Cmd/Qry`、`CO`、`DomainEvent`、`ErrorCode`。
2. **Step 2 建领域（`domain`）**：设计核心 `Entity` / `VO` 行为、跨实体 `DomainService`、以及需要外部提供的 `Gateway` 接口。
3. **Step 3 填基建（`infrastructure`）**：写 `DO`、`Mapper` / RPC Client、`Convertor`、`GatewayImpl`、`DomainEventPublisher`。
4. **Step 4 写编排（`app`）**：写 `CmdExe`（串联编排 + 事务）、`QryExe`（读直通）、`event/handler`（异步后续编排）、`ServiceImpl`（路由 + `@CatchAndLog`）。
5. **Step 5 接入口（`adapter`）**：薄薄一层 `Controller` / `MqConsumer` / `XxlJobHandler` 调 `ServiceI`。

#### 2 套综合实战沙盘
- **沙盘 A（电商完整需求）：“用户使用满减优惠券提交订单”**
  - 需求说明：用户在 App 点击下单 → 校验参数 → 查商品价格与优惠券 → 校验优惠券满减与有效期并计算实付金额 → RPC 调库存服务锁库存 → 落订单库 → 发“订单已创建”领域事件（异步由 `handler` 触发发超时关单延迟消息）→ 返回订单号。
  - **子任务 A1（类清单与分层/分包构建）**：从 15 个候选类（含 `OrderController`、`OrderServiceI`、`OrderCreateCmd`、`OrderErrorCode`、`OrderCreateCmdExe`、`OrderCreatedEventHandler`、`Order`、`Coupon`、`InventoryGateway`、`InventoryGatewayImpl`、`OrderConvertor`、`OrderDO` 以及 3 个多余/错误干扰类）中挑出正确类并放到对应层与包。
  - **子任务 A2（全链路调用排序）**：把 9 个跨层执行步骤按真实运行时序排好顺序，并标出“哪里发生了依赖倒置”、“哪里触发了事务边界”、“哪里抛出了 `BizException`”。
  - **子任务 A3（架构扩展追问）**：后续要新增“XXL-JOB 定时扫描超时未付订单并自动取消退券”，哪些新类放在哪一层？哪几层核心代码可以直接复用？
- **沙盘 B（对接本地源码改造）**：在 `cola-samples/craftsman` 中新增“开源项目贡献指标（`OpenSourceMetric`）”全五层类规划与链路串联，打通“HTML 沙盘通关 → IDEA 亲手写代码”的最后一公里。

---

## 四、沉淀与交付规划

1. **方案文档（已完成）**：本方案已沉淀至 `<COLA_REPO>/COLA-DDD-互动学习与测试HTML设计方案.md`，与 [COLA-DDD-保姆级学习指南.md](./COLA-DDD-保姆级学习指南.md) 同目录，便于长期复盘。
2. **最终 HTML 产物（等你拍板后生成）**：`<COLA_REPO>/cola-ddd-trainer.html`。
