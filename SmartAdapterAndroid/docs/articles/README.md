# SmartAdapter 技术文章系列

本目录包含六篇可以独立发布的技术文章。它们由完整的 [SmartAdapter 源码与架构导读](../SmartAdapter_源码与架构导读.md) 延伸而来，不是简单拆分：每篇都按“真实问题 → 核心思路 → 实战代码 → 使用边界 → 总结”重新组织，先让读者知道为什么需要它，再进入源码和取舍。

本轮已按 2026-09-27 当前代码重新校对，重点补齐了单项内容展开、Paging Placeholder、Paging 交互与双快照实现。

## 发布顺序

1. [模型即 ViewType：SmartAdapter 核心架构与 Diff 机制](01_模型即ViewType_SmartAdapter核心架构与Diff机制.md)
2. [复杂列表状态如何外置：选择、树、手势与吸顶设计](02_复杂列表状态如何外置_选择树手势与吸顶设计.md)
3. [告别手工注册：SmartAdapter 的 KSP 与跨模块动态模板实践](03_告别手工注册_SmartAdapter的KSP与跨模块动态模板实践.md)
4. [把 Card 开发流程装进 Android Studio：为什么需要 SmartAdapter Codegen，以及如何使用](04_把Card开发流程装进AndroidStudio_SmartAdapterCodegen插件实践.md)
5. [AI 时代还需要 Codegen 吗？从固定模板到 SmartAdapter Skill](05_AI时代还需要Codegen吗_从固定模板到SmartAdapterSkill.md)
6. [多类型列表也能按需加载：SmartAdapter × Paging 3 实践](06_让Paging成为可选能力_SmartAdapter扩展模块与Builder演进.md)

## 六篇文章的分工

| 文章 | 核心问题 | 主要内容 |
| --- | --- | --- |
| 第一篇 | 如何拆掉巨型 Adapter | Delegate 类型路由、统一快照、Diff、位置换算、稳定 ID |
| 第二篇 | 复杂 UI 状态应该放在哪里 | Selection、Item Expansion、Tree、Interaction、Animation、Decoration、Sticky |
| 第三篇 | 多模块如何自动注册并提前发现冲突 | KSP、Gradle 聚合、动态 Parser |
| 第四篇 | 为什么需要并如何使用固定脚手架 | 安装、向导参数、生成结果、适用场景、使用边界 |
| 第五篇 | AI 如何替代模板劳动但保留确定性约束 | AI/Codegen 分工、Skill 设计、使用方式、编译期验收 |
| 第六篇 | 多类型列表为什么需要 Paging | 接入方式、Placeholder、交互回写、外置状态、双快照实现与边界 |

## 发布前处理建议

- 将 Mermaid 图导出为 PNG 或 SVG，避免目标平台不支持 Mermaid。
- 根据发布平台添加仓库地址、作者信息和系列合集链接。
- 每篇发布后，把真实文章地址回填到其他文章的系列导航中。
- 代码仓库正式公开或发布制品前，保留文中的 `Unreleased` 说明。
- 建议每篇使用不同的头图，但保持标题格式、配色和系列编号一致。
