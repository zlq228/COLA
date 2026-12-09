# `project-style-guard` · 项目架构与编码规范守护 Skill

> 配套文章：《【架构】基于Alibaba COLA的保姆级DDD架构学习指南》
>
> **核心理念**：先让 AI **实证扫描**当前仓库、提炼真实架构与编码风格并沉淀到 `AGENTS.md`（静态宪法）；之后每次写代码前强制读取 `AGENTS.md` 并对齐同层**标杆类**，最后配合编译/单测/ArchUnit 硬护栏验收——**不限语言和框架**（内置 COLA / DDD 专项检查表，同时适用于 Spring MVC、Go、TypeScript 等仓库）。

## 目录结构

```text
project-style-guard/
├── README.md                          # 使用说明（本文件）
├── SKILL.md                           # 核心 Skill 入口（Mode A 风格沉淀 / Mode B 依规编码 / Mode C 规范体检）
└── references/
    ├── agents-md-template.md          # AGENTS.md 精炼模板（控制在 150 行内）
    └── cola-ddd-checklist.md          # COLA / DDD 分层与高频踩坑检查表（按需加载）
```

## 三种工作模式

| 模式 | 什么时候用 | 一句话触发示例 |
| :--- | :--- | :--- |
| **Mode A · 风格沉淀** | 首次接手项目 / 缺少 `AGENTS.md` / 架构升级后 | “用 `project-style-guard` 梳理当前项目的架构和编码风格，沉淀到 `AGENTS.md`” |
| **Mode B · 依规编码** | 日常开发新需求、加接口、改逻辑 | “按照 `AGENTS.md` 和 `project-style-guard` 的规范，新增一个开源贡献指标接口” |
| **Mode C · 规范体检** | 写完代码做自查 / Code Review / 沉淀新约定 | “用 `project-style-guard` 检查我当前 `git diff` 有没有跨层或违反项目风格的地方” |

## 快速安装

将整个 `project-style-guard/` 文件夹复制到对应 AI 编程工具的 Skills 目录即可：

- **项目级（推荐，团队共享）**：
  - 通用跨工具标准：`<your-repo>/.agents/skills/project-style-guard/`
  - Claude Code：`<your-repo>/.claude/skills/project-style-guard/`
- **全局级（所有仓库可用）**：
  - Antigravity：`~/.gemini/config/skills/project-style-guard/` 或 `~/.agents/skills/project-style-guard/`
  - Claude Code：`~/.claude/skills/project-style-guard/`
  - Codex：`~/.codex/skills/project-style-guard/`

> **提示**：如果你使用 Cursor 等支持 Rules 的工具，也可以直接让 AI 执行 Mode A 生成根目录 `AGENTS.md`，Cursor 会自动读取生效。

## 进阶建议：软约束 + 硬护栏

Prompt / `AGENTS.md` / `SKILL.md` 属于**软约束**，建议在仓库中配合**确定性硬护栏**：
1. **Maven 多模块物理隔离**（如 COLA `craftsman`，`domain/pom.xml` 不引入 ORM/Web 依赖，违规直接编译报错）。
2. **ArchUnit 架构守护测试**（适合单模块分包项目，CI 自动校验分层依赖方向）。
3. **持续回流**：每次 Review 纠正了 AI 的坏习惯，就顺手在 `AGENTS.md` 里补 1 条正向约定。
