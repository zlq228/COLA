---
name: project-style-guard
description: Align AI coding with repository architecture and coding conventions via AGENTS.md. Trigger when bootstrapping or refreshing AGENTS.md from existing code, implementing features that must follow repository style and layer boundaries, or auditing/updating convention drift.
---

# Project Style Guard

保持 AI 生成代码与当前仓库的**真实架构边界、命名体系和隐性约定**一致。所有规范以**实证扫描（evidence-first）**为唯一来源，用根目录 `AGENTS.md` 作为单一事实源（single source of truth），并在编码时锚定仓库内的**标杆类（reference class）**。

## 分支路由

根据当前任务进入对应分支：

| 分支 | 适用场景 | 入口 |
| :--- | :--- | :--- |
| **Mode A · 风格沉淀** | 首次接入仓库、缺少 `AGENTS.md`，或用户要求梳理/刷新项目编码规范 | 执行「Mode A」 |
| **Mode B · 依规编码** | 在当前仓库新增功能、修改接口、重构或修复问题 | 执行「Mode B」 |
| **Mode C · 规范体检** | Review 当前变更是否违背架构/风格，或将新约定增量回写 `AGENTS.md` | 执行「Mode C」 |

---

## Mode A · 梳理项目风格并沉淀 `AGENTS.md`

### Step 1：摸底仓库骨架与依赖边界
1. 读取顶层目录结构与构建配置（如 `pom.xml` / `build.gradle` / `go.mod` / `package.json`），记录语言版本、核心框架与包管理器。
2. 若为多模块工程，逐一读取子模块构建文件，整理**真实模块依赖矩阵**（标出零内部依赖的核心模块与契约模块）。
3. 检查是否已有 `AGENTS.md` / `CLAUDE.md` / `.editorconfig` / Lint / ArchUnit 配置，避免与既有硬约束冲突。

**完成标准**：能列出每个模块/顶层包的职责及真实的编译期依赖箭头，无猜测项。

### Step 2：抽样精读 1 条写链路 + 1 条读链路
1. 选 1 个近期维护、结构最典型的写操作，顺着调用链读完每一层（入口 → 编排 → 领域/核心 → 持久化/外部 RPC）。
2. 选 1 个典型读操作，核实是复用领域层还是采用 CQRS 读直通。
3. 从真实源码提炼 7 项**隐性约定**（每项附 1 个真实标杆文件路径）：
   - **分层与子包归位**（入口、契约、编排、领域、基建、事件、定时任务）
   - **对象后缀与转换位置**（如 `Cmd`/`Qry`/`CO`/`DTO`/`DO`/`VO` 与 `Convertor`/`Assembler` 归层）
   - **依赖注入与装配风格**（构造器注入 vs `@Resource` vs `@Autowired`、Lombok 用法）
   - **校验与事务边界**（格式校验、判空、业务规则校验、`@Transactional` 落点）
   - **异常与日志约定**（业务异常 vs 系统异常、错误码存放层、统一拦截/日志注解）
   - **外部 RPC / MQ / 缓存封装方式**（防腐层 `Gateway` 命名与报文翻译习惯）
   - **测试风格**（纯内存单测 vs 集成测试、命名与框架、是否存在架构守护测试）

**完成标准**：7 项约定均对应仓库内的真实代码证据；遇到仓库内混用多种写法时，记录**推荐主流写法**并注明历史遗留例外。

### Step 3：生成或增量更新 `AGENTS.md`
1. 读取 [`references/agents-md-template.md`](references/agents-md-template.md)，按该结构精炼产出根目录 `AGENTS.md`。
2. 仅写入**工具/配置文件未直接表达的约定、架构红线、原因取舍与标杆类路径**；将正文控制在 **150 行以内**，确保每次会话加载时注意力不稀释。
3. 若仓库已存在 `AGENTS.md`，保留人工维护的有效条款，仅以最小 diff 更新漂移或缺失部分。
4. 完成后向用户汇报：新增/更新了哪些规则、发现哪些历史混用点需要人工拍板。

**完成标准**：`AGENTS.md` 已落盘（或在只读/待确认模式下输出完整 diff），全文无未验证的脑补类名或路径。

---

## Mode B · 遵循项目规范实现需求

### Step 1：对齐规范与标杆类
1. 读取根目录 `AGENTS.md`。若不存在，先向用户说明缺少规范文件，询问是先运行 **Mode A** 生成，还是仅在本次按现场抽样对齐。
2. 若仓库采用 COLA / DDD 分层架构，按需读取 [`references/cola-ddd-checklist.md`](references/cola-ddd-checklist.md)。
3. 在每个即将修改的层/包中，先打开 **1 个同类标杆类**（例如写新 `CmdExe` 前先读一个现有 `CmdExe`），核对包路径、父类、注解、异常与返回包装。

**完成标准**：在动手写代码前，明确本次涉及的**文件清单**、**每个文件归属的分层/子包**及**对应的标杆类**。

### Step 2：按架构顺序最小改动施工
1. 多文件新功能先给出简洁修改计划（模块 → 文件 → 职责），待确认后动手；局部小改动直接执行。
2. 若为 COLA / DDD 架构，优先按 **契约（`client`）→ 领域（`domain`）→ 基建（`infrastructure`）→ 编排（`app`）→ 入口（`adapter`）** 顺序落码。
3. 严守**正向目标**：
   - 将每个新建/修改类的命名后缀、包位置、注解、注入方式、异常与日志风格与标杆类保持一致。
   - 将本次改动严格收敛在需求范围内，保持无关代码原样。
   - **硬护栏**：禁止引入跨层依赖或循环依赖；当需要新能力而当前层无权直接依赖目标层时，通过依赖倒置（在调用方/领域层定义接口、在基础设施层实现）解决。

**完成标准**：需求涉及的各层代码与必要单元测试编写完毕，无临时调试代码与硬编码密钥。

### Step 3：规范自检与硬护栏验证
1. 逐项核对 `AGENTS.md` 中的编码自查清单（若是 COLA/DDD 项目，同步核对 [`references/cola-ddd-checklist.md`](references/cola-ddd-checklist.md)）。
2. 运行与本次改动直接相关的构建、静态检查或单元测试（如 `mvn test`、ArchUnit 架构守护测试）。
3. 交付汇报时明确列出：**修改文件清单**、**对齐的标杆类**、**已通过/未运行的验证命令**，且在未获明确授权时不执行 `git add` / `commit` / `push`。

**完成标准**：所有自检项有明确结论，验证结果如实汇报（失败则直接说明原因并修复或停下）。

---

## Mode C · 变更体检与约定回流

1. 查看当前变更（如 `git diff`），逐文件对照 `AGENTS.md` 检查：分层归位、模块依赖、`import` 方向、对象后缀、转换器位置、异常/事务/日志与标杆类一致性。
2. 将发现的问题按 **硬红线违规（必改）** 与 **风格不一致（建议对齐）** 分级输出，并给出具体修复位置与正向改法。
3. 若本次 Review 暴露出**尚未写入 `AGENTS.md` 的团队新约定**或**用户刚刚纠正的偏好**，提议以 1~3 行精炼条款增量回写 `AGENTS.md`。

**完成标准**：每个变更文件均已核查完毕，违规项均有可执行的修改建议。
