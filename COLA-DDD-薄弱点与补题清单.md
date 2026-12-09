# COLA / DDD 个人薄弱点与后续 HTML 补题清单

> **文件用途**：持续记录学习 COLA / DDD 过程中的每一个提问、概念盲区、错题卡点与动手薄弱项，方便后续直接按此清单向 [cola-ddd-trainer.html](./cola-ddd-trainer.html) 补充针对性考题和编码练习。
>
> **维护约定**：后续每次提问或暴露新卡点，都会按编号持续追加到本文件中。

---

## 薄弱点总览索引

### ✅ 已更新至 HTML（`#01` ~ `#12`）

| 编号 | 所属维度 | 薄弱点 / 提问主题 | 当前状态 | 建议补题题型 |
| :--- | :--- | :--- | :--- | :--- |
| `#01` | 对象与契约 | `Cmd` / `Qry` 的定位（入参归属与读写边界） | 已厘清（已入 HTML） | 场景判断（单选/分类） |
| `#02` | 领域建模 | 值对象（VO）与实体（Entity）的区别、落库方式与不可变性 | 已厘清（已入 HTML） | 概念辨析 + 代码对比 |
| `#03` | 分层协作 | `app` 层（`CmdExe`）的角色定位与 MVC Service 的映射 | 已厘清（已入 HTML） | 代码分工归位 |
| `#04` | 领域事件 | 领域事件 `XxxEvent` 的判断标准及与 MQ 消息体的关系 | 已厘清（已入 HTML） | 场景甄别（算不算领域事件） |
| `#05` | 工程基建 | `XxxTemplate`（`RestTemplate` 等）的身份与分层归属 | 已厘清（已入 HTML） | 批量归位题 |
| `#06` | 依赖规则 | Maven **模块级**循环依赖的形成机制（为何类不互引也循环） | 已厘清（已入 HTML） | 依赖闭环排雷题 |
| `#07` | 依赖规则 | “依赖（A → B）”的本质含义与依赖倒置（DIP）方向 | 已厘清（已入 HTML） | 箭头 ↔ 代码/pom 翻译题 |
| `#08` | 工程神秘包 | `app/event/handler` vs `adapter/mq` 的区别（含注解边界） | 已厘清（已入 HTML） | 注解归层辨析题 |
| `#09` | 校验分层 | 复杂扩展业务规则（满减）为何放 `domain`；判空/防重/鉴权如何拆层 | 已厘清（已入 HTML） | 高阶校验分类 + 场景辨析 |
| `#10` | 辅助包与手写落地 | `Convertor` / `RuleFactory` 归位；规则链“听懂但写不出来” | 已厘清（已入 HTML，需手写巩固） | **手写闭环编码题 / 代码填空题** |
| `#11` | 转换类归层矩阵 | `OrderAssembler（Entity→CO）` 为何放 `app` 而非 `adapter/client`；各类 `Convertor` 放哪层 | 已厘清（已入 HTML） | 转换类多场景归层矩阵题 |
| `#12` | CQRS 读写分离 | 什么是“CQRS 读（读直通）”，为何查列表不走 `domain` | 已厘清（已入 HTML） | 读写链路对比与反模式排雷题 |

---

### 🆕 新增 · 尚未更新至 HTML（`#13` 起）

| 编号 | 所属维度 | 薄弱点 / 提问主题 | 当前状态 | 建议补题题型 |
| :--- | :--- | :--- | :--- | :--- |
| `#13` | 领域事件深挖 | 领域事件本质 vs MQ 载体（进程内解耦 vs 跨服务广播）及为何放 `client` | 已厘清（**待更新 HTML**） | 载体与归层场景辨析题 |
| `#14` | Spring 内存事件 | `ApplicationEventPublisher` + `@EventListener` 机制、防串台与事务边界 | 已厘清（**待更新 HTML**） | 串台排雷 + 事务时机选择题 |
| `#15` | 跨服务 RPC 归层 | 微服务双向引包、`client` 契约边界，以及 `@DubboService`/`@DubboReference` 归层 | 已厘清（**待更新 HTML**） | 进出流量与注解归位矩阵题 |

---

## 详细记录（供后续设计 HTML 考题直接参考）

### `#01` `Cmd`（写命令）与 `Qry`（查请求）的定位与边界
- **原始困惑**：`Cmd` 和 `Qry` 是不是别人调用我们传过来的入参，类似写数据库、查数据库？
- **核心纠偏与要点**：
  1. 确实都是**外部调用我们系统时传进来的入参**（位于 `client` 层），调用方包括前端 HTTP、上游微服务 RPC、MQ 消费/定时任务转发。
  2. 分界线是**“是否改变业务状态/产生副作用”**，而不局限于写库/查库（写 Redis、调下游 RPC 锁库存、触发重算分数都用 `Cmd`；纯只读查询条件用 `Qry`）。
  3. 方向区分：**别人调我**的入参用我的 `client` 里的 `Cmd/Qry`（出参用 `CO`）；**我调别人**的 RPC 入参是对方服务的契约，封装在我的 `infrastructure/GatewayImpl` 里。
- **后续 HTML 补题建议**：出 1 道“方向 + 读写”辨析题，混入“我调下游库存服务的入参”作为干扰项，考是否错放进自己 `client`。

---

### `#02` 值对象（Value Object）与实体（Entity）的区别、落库与不可变性
- **原始困惑**：
  1. 值对象和领域模型的区别是什么？什么时候该用？
  2. 误以为值对象没有 ID 是因为“不存数据库”；误以为改值对象是在 `app` 层直接原地修改它的内部字段。
- **核心纠偏与要点**：
  1. 值对象**本身就是领域模型的一部分**（`domain` = 实体 `Entity` + 值对象 `VO` + 领域服务等）。
  2. 区分标尺：**有没有需要追踪生命周期的唯一 ID**（实体看 ID 判等；值对象无 ID、看全部属性值判等）。
  3. **会存库，但不单独建表**：存库时由 `Convertor` 拍平进主表多列或存成 JSON 列。
  4. **计算与修改**：主要在 `domain` 实体方法内部调用值对象方法；推荐设计为**不可变对象**（运算返回新对象整体替换，避免“改 A 误伤 B”）。
  5. 适用信号：成组绑定字段（`ShippingAddress`）、易错运算（`Money`）、固定格式校验（`DateRange`、`PhoneNumber`）；普通文本如 `remark` 不要过度封装。
- **后续 HTML 补题建议**：出 1 道“值对象常见 3 大误区排雷题”（① 不存库？② 在 `app` 原地 `setter` 改？③ 所有 `String` 都要包成 VO？）。

---

### `#03` `app` 层（`XxxCmdExe`）的角色定位 & 与 MVC Service 的映射
- **原始困惑**：既然折扣计算和改 `Money` 都放进了 `domain` 的 `Order` 实体里，那请求还经过 `app` 层吗？`app` 层还有什么用？`OrderDiscountCmdExe` 是不是就是 MVC 的 Service？
- **核心纠偏与要点**：
  1. **一定经过 `app` 层**。`Order` 实体不碰数据库、不控事务、不调外部 RPC、不发 MQ，只管纯内存业务规则。
  2. `app` 层（`CmdExe`）当总导演：开事务 `@Transactional` → 调 `Gateway` 查出实体 → 喊实体干业务活（`order.applyDiscount()`）→ 调 `Gateway.save()` 落库 → 调外部 RPC / 发事件 → 返回 `Response`。
  3. **与 MVC 映射**：传统 2000 行大杂烩 `ServiceImpl` 被 COLA 拆成三块——业务规则进 `domain`、SQL/RPC/DO 转换进 `infrastructure`、**流程编排按用例拆成一个个 50~80 行的 `XxxCmdExe` 留在 `app`**（门面 `OrderServiceImpl` 只负责路由 + `@CatchAndLog`）。
- **后续 HTML 补题建议**：出 1 道“给订单减 5 块钱”的职责拆分题，把 6 个步骤（开事务、查 `Order`、校验状态并扣减 `Money`、存库、发事件、返回 `CO`）分别归属到 `app` 与 `domain`。

---

### `#04` 领域事件（`DomainEvent`）的理解与落地形态
- **原始困惑**：怎么理解领域事件？怎么样才算领域事件？`XxxEvent` 是不是就是生产者发往 MQ 的消息体本身？
- **核心纠偏与要点**：
  1. 本质：**业务里刚刚真实发生过的一件大事的广播通知**（用于主流程落库后，异步解耦触发多个下游/后续动作）。
  2. 4 条判断标准：① 过去式命名（`OrderPaidEvent`，非祈使句）；② 有业务意义（非“缓存过期/按钮点击”等技术事件）；③ 有需要联动的后续动作且允许最终一致；④ 自包含核心不可变事实字段。
  3. 落地形态：跨微服务时，`XxxEvent` **就是发往 RocketMQ/Kafka 的消息体本身**（因此放 `client` 层供下游共享反序列化）；同进程解耦时也可通过 Spring `ApplicationEventPublisher` 在内存广播。
- **后续 HTML 补题建议**：出 1 道“以下 5 个哪些算领域事件、哪些不算”的甄别题（混入 `CreateOrderEvent` 祈使句、`RedisKeyExpiredEvent` 纯技术事件等）。

---

### `#05` `XxxTemplate`（如 `RestTemplate`）的身份与分层归属
- **原始困惑**：代码里看到 `RestTemplate restTemplate;`，不确定 `XxxTemplate` 是什么类型的数据。
- **核心纠偏与要点**：
  1. 它**不是业务数据对象**，而是 Spring 生态操作外部系统/中间件的**客户端工具 Bean**（封装建连、发请求、序列化、关连等样板逻辑）。
  2. 常见家族：`RestTemplate` / `RestClient`（发 HTTP）、`RedisTemplate`（读写 Redis）、`RocketMQTemplate` / `KafkaTemplate`（发 MQ）、`JdbcTemplate`（执行 SQL）→ **统统属于技术基建，放 `infrastructure`，严禁进 `domain`**；例外：`TransactionTemplate`（编程式事务）可放 `app` 的 `CmdExe`。
- **后续 HTML 补题建议**：在“工程杂项归位题”里加入 `RedisTemplate`、`RocketMQTemplate`、`RestClient` 考察基建识别。

---

### `#06` Maven 模块级循环依赖的理解
- **原始困惑**：`OrderCreateCmd` 引用 `OrderItemDO`，但 `OrderItemDO` 没引用 `OrderCreateCmd`，循环依赖到底循环在哪里？
- **核心纠偏与要点**：
  1. Maven 循环依赖是**模块（`pom.xml`）级别**的，不是单类级别的。
  2. 原本已有 `order-infrastructure → order-client`（`infra` 要发 `client` 的事件或转 `CO`）；若 `order-client` 里哪怕只有 1 个类 `import` 了 `order-infrastructure` 的 `DO`，就必须在 `client/pom.xml` 反向引入 `infrastructure`，立刻形成模块死锁，Maven 编译直接报 `cyclic reference`。
- **后续 HTML 补题建议**：出 1 道“为什么 A 类引用 B 类、B 类没引用 A 类，Maven 依然报循环依赖？”的原理选择题。

---

### `#07` “依赖（A → B）”这个词的本质与依赖倒置方向
- **原始困惑**：不太明白“依赖”这个词本身代表什么，容易跟“运行时谁调用谁”混淆；确认 `infrastructure` 依赖 `domain` 是不是 `infrastructure/pom.xml` 里写 `domain`。
- **核心纠偏与要点**：
  1. 在 Java/Maven 中，**A 依赖 B = `A/pom.xml` 写了 `<dependency>B</dependency>` + A 的 `.java` 顶部 `import` 了 B 里的类**（不管是调用方法、用做入参出参，还是 `implements` 实现 B 的接口）。
  2. `infrastructure → domain`：`infrastructure` 是依赖方（`pom.xml` 里引 `domain`，源码里 `implements` `domain` 的 `Gateway` 接口），`domain` 是被依赖方。
  3. `domain` 和 `client` 都是零内部模块依赖的“终点站”。
- **后续 HTML 补题建议**：出 1 道“根据一段 Java `import` / `implements` 代码片段反推 `pom.xml` 应该写哪条依赖箭头”的逆向题。

---

### `#08` `app/event/handler`（领域事件处理器） vs `adapter/mq`（外部 MQ 消费者）
- **原始困惑**：外部 MQ 消费和定时任务都能理解，但搞不清 `app/event/handler` 的场景，以及它和 `adapter/mq` 消费的区别（误以为不管有没有 `@MQ` 注解都放 `EventHandler`）。
- **核心纠偏与要点**：
  1. **看外部接入框架注解定层**：凡是贴了 `@PostMapping`、`@RocketMQMessageListener`、`@KafkaListener`、`@XxlJob` 等外部接入框架注解的薄入口类，**全部放 `adapter`**。
  2. **`app/event/handler` 是事件版的 `CmdExe`**，专注事件触发后的业务编排，**不贴外部 MQ/HTTP/Job 框架注解**（要么贴进程内 Spring `@EventListener`，要么由 `adapter` 的 `MqConsumer` 拆完外部包裹后直接调用它）。
  3. 当走外部 MQ 时，两者是上下游搭档：`MqConsumer (adapter)` 接消息反序列化 → 调 `EventHandler / CmdExe (app)` 编排业务。
- **后续 HTML 补题建议**：出 1 道“看类上注解和职责，把 `@RocketMQMessageListener` 消费者、进程内 `@EventListener` 处理器、`@XxlJob` 定时入口分别归位”的辨析题。

---

### `#09` 校验逻辑分层：易变业务规则 vs 判空 / 防重 / 鉴权
- **原始困惑**：
  1. 错把“满 200 减 30 校验”选进了 `app`，误以为“不变的基础校验放 `domain`，以后会不断扩展的满减规则应放 `app`”。
  2. 疑惑：判空、防重、鉴权也需要复用，为什么不分别放 `adapter` 或 `domain`？
- **核心纠偏与要点**：
  1. **越复杂、越容易扩展的核心业务规则（满减、满折、品类券、叠加算价），越必须放 `domain`**，并在 `domain` 里用策略/规则链拆开，才能同时支撑开闭扩展 + 多用例复用（购物车试算、结算预览、提交订单、秒杀下单）+ 0.1 秒纯内存单测。
  2. **3 个易混词拆解**：
     - **判空**：入参判空放 `client/adapter`（`@NotBlank/@Valid`）；查库结果判空（`coupon == null`）放 `app`（`CmdExe`）。
     - **防重（幂等）**：需要复用，但属于**横向技术复用**（靠 Redis 锁/幂等表），通过 AOP `@Idempotent` 挂在 `adapter`/`app`，**不进 `domain`**。
     - **鉴权**：系统登录 Token / 接口角色鉴权放网关/`adapter`；**业务归属与资格规则**（如“不能取消他人订单”、“非黑钻不能买专属商品”）放 `domain` 实体或 `DomainService`。
- **后续 HTML 补题建议**：
  1. 新增 1 道“高阶校验细分归位题”，专门对比：入参判空 vs 查库判空、登录鉴权 vs 业务归属校验、幂等防重 vs 满减规则。
  2. 新增 1 道反常识思辨题：“未来营销优惠种类会从 3 种扩展到 20 种，应该放 `app` 还是 `domain`？为什么？”

---

### `#10` 辅助“神秘包”归位 & 规则链代码落地（重点补编码题！）
- **原始错题与困惑**：
  1. `OrderConvertor（DO ↔ Entity）`：曾误选 `domain` → 已通过依赖方向自己推导明白，必须放 `infrastructure`（转换类放在“同时看得见两层”的依赖箭头起点层）。
  2. `PromotionRuleFactory`：曾误选 `app`，且对“规则链”场景和本地 [ChargeRuleFactory.java](./cola-samples/charge/src/main/java/com/huawei/charging/domain/charge/chargerule/ChargeRuleFactory.java) / [CompositeChargeRule.java](./cola-samples/charge/src/main/java/com/huawei/charging/domain/charge/chargerule/CompositeChargeRule.java) 代码逻辑难以理解；**听懂后仍觉得自己写不出来**。
- **核心要点与模板沉淀**：
  - 规则链 4 件套“闭眼填空模板”：
    1. `XxxContext`（托盘：装一路变化的剩余金额/剩余时长）
    2. `XxxRule` 接口（`priority()` + `apply(ctx)`）
    3. 具体规则类（把每个 `if` 分支剪贴成 1 个小类，注意防负数等边界，修改并写回 `ctx`）
    4. `CompositeXxxRule`（先按 `priority` 排序，再 `for` 循环让 `ctx` 依次穿过每个规则）
- **后续 HTML 补题建议（高优先级）**：
  - 在第 6 关新增 **`6-6` 规则链闭环代码填空 / 手写实战题**（场景：500 元商品依次过“满 300 减 50 → VIP 95 折 → 无门槛减 20 红包且最低兜底 0 元”，考察 `Context` 更新、防负数边界、优先级排序、`for` 循环串行传递，以及不碰数据库的 `domain` 纯净性）。

---

### `#11` `OrderAssembler（Entity → CO）` 归属与 `Convertor` 全家桶分层矩阵
- **原始困惑**：
  1. 对外 `CO` 是返回给前端的 `Response`，`OrderAssembler（Order → OrderDetailCO）` 为什么不放 `adapter`（Controller）或 `client`，而是放 `app`？
  2. 以 `Convertor` 为例：`DO ↔ Entity`、`DO ↔ CO`、`Entity ↔ CO`、`CO ↔ VO` 不同对象之间转换都可以叫 `Convertor`（或 `Assembler`），是否需要根据转换双方放到不同层？
- **核心纠偏与要点**：
  1. **不能放 `client`**：`OrderAssembler` 需要 `import domain` 的 `Order`，而 `client` 严禁依赖 `domain`。
  2. **为什么放 `app` 而不是 `adapter`（Controller）**：
     - 看 `client` 接口契约：`OrderServiceI.getOrderDetail(qry)` 的返回值**本身就是 `SingleResponse<OrderDetailCO>`**。`app` 层实现 `OrderServiceI` 时就必须完成 `Order → OrderDetailCO` 拼装，不能把 `domain` 实体直接吐给 `adapter`。
     - **多入口复用**：HTTP `Controller`、小程序、Dubbo RPC 入口都调同一个 `OrderServiceI`，统一拿到现成的 `OrderDetailCO`，无需每个入口重复拼装。
  3. **转换类命名与万能归层公式（谁同时看得见两边，就放谁家）**：
     - 命名：`Convertor` / `Assembler` 本质都是对象翻译官，看团队习惯；
     - **`DO ↔ Entity`** → **`infrastructure`**（`infra → domain`）；
     - **`DO ↔ CO`**（CQRS 读直通）→ **`infrastructure`** 或 **`app`**（`QryExe`）；
     - **`Entity ↔ CO / Cmd`** → **`app`**（`app → domain` 且 `app → client`）；
     - **`CO ↔ 某端专属 VO`**（如老 H5 特殊展示包装）→ **`adapter`**（`adapter` 只碰 `CO`，依然不碰 `domain` 实体）。
- **后续 HTML 补题建议**：出 1 道“转换类 4 种场景批量归层题”，专门考 `DO↔Entity`、`Entity↔CO`、`DO↔CO`、`CO↔WapVO` 各自放哪一层，并追问“为什么 `Controller` 拿不到 `Order` 实体”。

---

### `#12` 什么是“CQRS 读（CQRS 读直通）”？
- **原始困惑**：不明白“CQRS 读”这个术语代表什么意思。
- **核心纠偏与要点**：
  1. **CQRS 全称**：Command Query Responsibility Segregation（**命令与查询职责分离**），大白话就是**“写操作和读操作，各走各的路，不要硬挤同一条道！”**
  2. **两条路的区别**：
     - **写操作（Command / `CmdExe`）**：老老实实走 **`app` → `domain`（充血实体校验规则）→ `Gateway` → `Mapper`**，保业务正确性。
     - **纯读操作（Query / `QryExe`，“CQRS 读直通”）**：比如分页查列表、后台多表 join 搜索、导出报表，**直接跳过 `domain` 层**，在 `app` 层的 `QryExe` 里直接调 `Mapper`（或 ES/Redis）查出 `DO`，转成 `CO` 返回！
  3. **为什么要读直通？** 列表查询经常涉及 4 张表 join 展示几十条数据，如果强行经过 `domain` 把几十个完整聚合根（订单+明细+优惠券+物流）全组装出来只为展示 5 个字段，既写得累赘又会导致严重的 N+1 SQL 性能灾难。
  4. **本仓库真实源码**：[ATAMetricQryExe.java](./cola-samples/craftsman/craftsman-app/src/main/java/com/alibaba/craftsman/command/query/ATAMetricQryExe.java#L17-L32) 直接 `@Resource private MetricMapper metricMapper;` 查出 `List<MetricDO>` 转 `ATAMetricCO` 返回，全程不碰 `domain`。
- **后续 HTML 补题建议**：出 1 道“写操作 vs 纯列表读操作链路选择”对比题，强化“写走 `domain` 保规则，读走 `QryExe → Mapper` 保性能”。

---

<!-- ================================================================== -->
## 🆕 分割线：以下为新增薄弱点（尚未更新至 `cola-ddd-trainer.html`）
<!-- ================================================================== -->

> **状态说明**：上方 `#01` ~ `#12` 已同步更新过一版 HTML；下方 `#13` 起为新沉淀的卡点与深挖问题，**尚未写入 HTML 题库**，后续补题时直接从此分割线往下同步即可。

---

### `#13` 领域事件本质 vs MQ 载体（进程内解耦 vs 跨服务广播）及为何放 `client`
- **原始困惑**：
  1. 领域事件到底是什么、代码长什么样？
  2. 领域事件本来应该是不同领域之间解耦的表达，跟 MQ / Kafka 没关系才对，为什么回答和源码里还是提到 MQ，而且还放在 `client` 里？
- **核心纠偏与要点**：
  1. **概念（What）与载体（How）要拆开**：领域事件本质是**解耦机制**（发布方只广播“已发生的事实”，不硬编码调下游），**本身不绑定 MQ**；MQ / 内存事件只是不同的“传输载体”。
  2. **两种典型落地场景**：
     - **场景 A：同服务内不同领域解耦（进程内）** → 用 Spring 内存事件 `ApplicationEventPublisher` / `EventBus` 即可，**不需要 MQ**，也不必放 `client`（放 `domain` 内部即可）。
     - **场景 B：跨微服务通知外部领域（进程外）** → 内存事件跨不了进程，必须借 **RocketMQ / Kafka** 广播（同时还能持久化、重试防丢消息），且外部服务需要反序列化消息体，因此事件类必须放到对外共享的 **`xxx-client`** 里。
  3. **COLA 源码的务实约定**：参考 [DomainEventPublisher.java](./cola-samples/craftsman/craftsman-infrastructure/src/main/java/com/alibaba/craftsman/common/event/DomainEventPublisher.java#L5-L12) 作者注释（Demo 走内存 EventBus，生产走 MQ）以及 [MetricItemCreatedEvent.java](./cola-samples/craftsman/craftsman-client/src/main/java/com/alibaba/craftsman/dto/domainevent/MetricItemCreatedEvent.java) 的路径。COLA 不强制把“内部领域事件”和“跨服务集成事件（Integration Event）”拆成两套类，直接约定对外广播的 `XxxEvent` 统一放 `client/dto/domainevent/`——同步契约看 `ServiceI + Cmd/CO`，异步契约看 `DomainEvent`。
  4. **一句话区分 `Cmd` 与 `Event`**：`Cmd` 是祈使句（“请你去下单”，还没发生、可能被拒）；`Event` 是过去式（“订单已支付”，客观事实、只做通知）。
- **后续 HTML 补题建议**：出 1 道“领域事件载体与归层辨析题”，考察：① 领域事件是否必须依赖 MQ？（否）；② 仅本服务内部流转的事件与跨微服务广播的事件分别如何选载体与归层？

---

### `#14` Spring 内存事件（`ApplicationEventPublisher` + `@EventListener`）机制、防串台与事务边界
- **原始困惑**：
  1. `ApplicationEventPublisher` 的底层 `Map<事件类, List<监听器方法>>` 需要我们自己写吗？发事件怎么发？`@EventListener` 是不是就是监听者？
  2. 如果两个业务场景的事件字段长得一模一样（都只有一个 `id`），A 要发给 B/C/D，E 要发给 F/G，会不会串台？
- **核心纠偏与要点**：
  1. **底层全自动，使用只要 3 步**：Spring 启动时自动扫描 `@EventListener` 维护事件类型到监听方法的映射表。业务代码只需：① 定义纯 POJO 事件类；② 发布方注入 `ApplicationEventPublisher` 调 `publishEvent(event)`；③ 监听方在方法上加 `@EventListener` 并写明参数类型。
  2. **按参数 Java 类型（Class）匹配，不是按字段匹配——防串台铁律**：
     - 如果 A 和 E 直接传裸 `Long id` / `String` 或共用同一个 `CommonEvent` 类，**真的会串台**（全员误收）。
     - **DDD 标准解法（99% 场景）**：**一件事一个独立事件类**（如 `OrderPaidEvent` vs `OrderCancelledEvent`），哪怕两者内部都只有一个 `orderId` 字段，因为 Class 不同，B/C/D 与 F/G 绝对隔离，且支持 IDEA 一键 `Find Usages` 追踪链路。
     - **补充解法**：同一类事件需按字段二次分流时，可用 `@EventListener(condition = "#event.type == 'VIP'")`（SpEL）；另外避免随意让事件类继承同一父类，防止监听父类的方法因多态误收子类事件。
  3. **同步/异步与事务边界**：`@EventListener` 默认同步执行（加 `@Async` 变异步）；发布方带 `@Transactional` 时，推荐改用 `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`，避免主事务回滚后监听者已错误执行。
- **后续 HTML 补题建议**：出 1 道“内存事件防串台 + 事务边界排雷题”，混入“直接 `publishEvent(orderId)` 传裸 `Long`”、“两个不同事件仅含相同 `id` 字段是否需拆成两个类”、“事务未提交就触发监听者”3 个实战高频坑。

---

### `#15` 跨微服务 RPC 双向依赖、`client` 契约边界与注解归层
- **原始困惑**：
  1. 我要调别的服务是不是引入对方的包？别人要调我是不是把接口和实体类打进自己的 `client`？
  2. RPC 相关注解（如 Dubbo / Feign）到底应该加在 COLA 的哪一层？
- **核心纠偏与要点**：
  1. **`client` 里放什么、不放什么**：别人调我时，把**纯接口（`XxxServiceI`）+ 轻量传输对象（`Cmd` / `Qry` / `CO` / `Event`）**放进 `xxx-client` 打 jar 发布。**注意：放的是 DTO/CO，绝不是 `domain` 里的领域实体（Entity）**，且 `client` 接口本身**不加任何 RPC 框架注解**（保持零框架依赖）。
  2. **方向 1：别人调我（流量进来 / Provider）**：
     - **Dubbo 标准规范**：`@DubboService` 加在 **`adapter/rpc/`**（如 `OrderDubboProvider implements OrderServiceI`，内部转发给 `app` 的 `OrderServiceImpl`）；
     - **Dubbo 常见简写**：部分项目为了省去转发壳子，会直接将 `@DubboService` 加在 **`app/service/`** 的 `OrderServiceImpl` 上；
     - **HTTP / OpenFeign 服务端**：`@RestController` + `@PostMapping` 加在 **`adapter/web/`**。
  3. **方向 2：我调别人（流量出去 / Consumer）**：
     - 在 **`infrastructure/pom.xml`** 引入对方打出来的 `yyy-client.jar`；
     - **`@DubboReference` 或 `@FeignClient` 统一收口在 `infrastructure` 层**（由 `XxxGatewayImpl` 实现 `domain/gateway/XxxGateway` 完成依赖倒置、超时降级与防腐转换），严禁直接散落到 `domain`。
  4. **双向流向万能口诀**：所有从外部**进来**的入口（HTTP / `@DubboService` / `@RocketMQMessageListener` / `@XxlJob`）在 **`adapter`**；所有向外部**出去**的调用（DB / Redis / `@DubboReference` / `@FeignClient` / MQ Producer）在 **`infrastructure`**；对外共享契约打包在 **`client`**。
- **后续 HTML 补题建议**：出 1 道“微服务双向进出流量与注解归位矩阵题”，把 `@DubboService`、`@DubboReference`、`@FeignClient`、`@RocketMQMessageListener`、`@EventListener` 分别归层，并加 1 道干扰项考“`order-client` 里能不能直接放 `domain` 的 `Order` 实体”。
