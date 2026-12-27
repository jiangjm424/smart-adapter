# 把 Card 开发流程装进 Android Studio：为什么需要 SmartAdapter Codegen，以及如何使用

新建一张 Card 看起来只是写个 Delegate，真正动手时却往往变成“文件找茬”：Kotlin 类、Model、XML、Parser、KSP、ViewBinding 和 Gradle 依赖，少一个都可能编译失败。

固定脚手架的价值，不是帮你少敲几十行代码，而是让每个人都从同一个正确起点出发。本文会拆解 SmartAdapter Codegen 到底生成什么、如何安装使用，以及哪些业务决策它不应该替你做。

系列导航：[核心架构与 Diff 机制](01_模型即ViewType_SmartAdapter核心架构与Diff机制.md) · [复杂列表状态如何外置](02_复杂列表状态如何外置_选择树手势与吸顶设计.md) · [KSP 与跨模块动态模板](03_告别手工注册_SmartAdapter的KSP与跨模块动态模板实践.md) · 本文 · [AI 时代的 Codegen 与 Skill](05_AI时代还需要Codegen吗_从固定模板到SmartAdapterSkill.md) · [SmartAdapter × Paging 3](06_让Paging成为可选能力_SmartAdapter扩展模块与Builder演进.md)

## 一、先搞懂：一张 Card 背后不只是一份 Kotlin 文件

在 SmartAdapter 中新增一张支持动态模板的 Card，通常要同时处理：

```text
ViewBindingDelegate
数据模型
DataParser
XML 布局
Delegate/Parser 注解
ViewBinding 配置
KSP 与 Gradle 插件
模块依赖
```

真正的业务代码可能只有几十行，但开发者需要先把这些工程连接全部配对。

手工创建时最常见的问题不是“不会写 RecyclerView”，而是遗漏某个细节：

- Card 类名与布局生成的 Binding 类名不一致；
- Parser Type 不是正整数，或者与现有模板冲突；
- `smartadapter-ksp` 被错误放进 `implementation`；
- 模块忘记开启 ViewBinding；
- 写了注解，却没有应用 KSP 或 SmartAdapter Gradle 插件；
- 在源码工程中错误添加远程依赖；
- 从旧 Card 复制代码，把无关事件和字段一起带过来。

Codegen 的价值，是让新增 Card 从一个“需要记住很多规则”的任务，变成一条明确的标准路径。

## 二、它的价值不是少写几行代码

如果只比较打字量，Card 模板并不复杂，复制一份旧代码也能完成。

Codegen 更重要的价值有四个。

### 1. 统一起点

所有人通过同一个入口创建 Card，默认得到相同的目录、命名、基类、注解和依赖结构。代码评审可以直接关注业务，而不是反复检查样板是否完整。

### 2. 降低首次接入成本

新成员不需要先理解 KSP、Parser 聚合、ViewBinding 和每个 Gradle Configuration，便可以得到一套可继续开发的结构。

### 3. 把错误前移

向导会检查类名、布局名、文件唯一性和 Data Type 格式。很多错误在点击 Finish 前就能发现，而不是等到 Gradle Sync 或运行页面时再处理。

### 4. 保持离线和确定性

同一组输入会生成同一组文件，不依赖网络、模型能力或临时上下文。对于受限网络环境、培训现场和批量标准化接入，这仍然很实用。

## 三、它会生成什么

假设在向导中输入：

| 参数 | 示例值 |
| --- | --- |
| Card Name | `Main` |
| Layout Name | `main_card_layout` |
| Data Model | `MainDataModel` |
| Data Type | `1001` |
| Package Name | `com.example.card` |

插件会生成：

```text
src/main/java/com/example/card/MainCard.kt
src/main/java/com/example/card/model/MainDataModel.kt
src/main/res/layout/main_card_layout.xml
```

其中 `MainCard.kt` 包含：

- 使用 `@SmartAdapterDelegate` 标记的 `MainCard`；
- 继承 `ViewBindingDelegate<MainDataModel, MainCardLayoutBinding>`；
- 使用 `@SmartAdapterParser(1001)` 标记的 Parser；
- 数据绑定和协议解析两个明确的 TODO。

模型文件提供最小字段结构，XML 提供可以立即预览和修改的 ConstraintLayout。

插件还会检查并补齐目标模块所需的工程配置：

- 开启 ViewBinding；
- 应用 SmartAdapter Gradle 插件；
- 应用与项目 Kotlin 版本匹配的 KSP 插件；
- 添加 `smartadapter`；
- 添加 `smartadapter-data-parser`；
- 把 `smartadapter-ksp` 加入 `ksp` Configuration；
- 添加 ConstraintLayout。

## 四、什么时候适合使用

Codegen 最适合下面几类场景：

- 第一次在新模块中接入 SmartAdapter；
- 创建服务端 `type + data` 驱动的标准 Card；
- 团队成员对 KSP 和 Gradle 配置不熟悉；
- 多人需要长期遵循统一文件结构；
- 培训或 Demo 中希望快速得到正确起点；
- 当前环境不能稳定使用在线 AI 工具。

下面这些情况则不建议强行使用：

- 只是修改已有 Card；
- Card 不需要动态 Parser；
- Delegate 必须注入页面级依赖或构造参数；
- 页面使用特殊 Empty、吸顶或状态卡片语义；
- 项目已经形成与默认模板不同的目录和架构；
- 生成后需要删除或重写大部分内容。

Codegen 是标准 Card 的快捷入口，不是所有列表需求的唯一入口。

## 五、如何构建和安装插件

SmartAdapter Codegen 位于独立工程：

```text
tools/smartadapter-codegen-plugin
```

在仓库根目录执行：

```shell
cd tools/smartadapter-codegen-plugin
./gradlew clean buildPlugin
```

当前安装包输出为：

```text
build/distributions/SmartAdapter Codegen-1.1.0.zip
```

安装步骤：

1. 打开 Android Studio 的 `Settings/Preferences`；
2. 进入 `Plugins`；
3. 点击齿轮菜单；
4. 选择 `Install Plugin from Disk...`；
5. 选择生成的 ZIP，不要解压；
6. 安装完成后重启 Android Studio。

当前插件声明支持的 IntelliJ Platform Build 范围为 `221` 至 `253.*`。如果 IDE 提示不兼容，需要先确认 Android Studio Build 版本是否处于该范围。

## 六、如何创建一张 Card

安装完成后，在目标 Android 模块中进入：

```text
File / New / Other / SmartAdapter Card
```

也可以在目标模块源码目录上点击右键，选择：

```text
New / Other / SmartAdapter Card
```

### 第一步：填写 Card Name

输入类名前缀，不需要包含 `Card` 后缀：

```text
输入：UserProfile
生成：UserProfileCard
```

### 第二步：确认 Layout Name

插件会根据 Card Name 推荐布局名：

```text
user_profile_card_layout
```

它会对应：

```text
UserProfileCardLayoutBinding
```

如需修改，可以直接在向导中调整，但必须符合 Android Layout 资源命名规则。

### 第三步：填写 Data Model

默认建议为：

```text
UserProfileDataModel
```

如果项目已有模型，可以将生成结果改为使用现有模型；但向导本身仍会创建一个模型文件，因此已有模型场景通常更适合手工接入。

### 第四步：填写 Data Type

Data Type 是与服务端约定的正整数模板 ID：

```text
1001
```

使用前应先在项目中搜索，确认该 ID 没有被其他 Parser 使用。向导负责格式校验，跨模块唯一性最终由 KSP 和 SmartAdapter Gradle 插件在构建时校验。

### 第五步：确认 Package Name

Package 决定 Card、Parser 和 Model 的生成位置。优先选择业务 Feature 自己的包，不要把所有 Card 集中放进一个没有领域归属的公共包。

点击 Finish 后，插件会生成文件、更新目标模块配置，并自动打开 Card 文件。

## 七、生成后必须完成什么

Codegen 生成的是正确骨架，不是完成后的业务功能。

### 1. 定义真实模型

把占位字段：

```kotlin
data class UserProfileDataModel(
    val id: Int,
)
```

替换成真实协议和页面需要的字段。模型提交给 Adapter 后应按不可变对象使用。

### 2. 实现数据绑定

完成：

```kotlin
override fun onBindItem(
    view: UserProfileCardLayoutBinding,
    pos: Int,
    item: UserProfileDataModel,
) {
    // 绑定真实 UI
}
```

同时根据业务身份补充 `areItemsTheSame()`、`areContentsTheSame()`，必要时再增加 Payload。

### 3. 实现协议解析

Parser 中会保留：

```kotlin
TODO("Parse data with the application's serialization configuration")
```

这里应使用项目已有的 Moshi、Gson、Wire 或统一序列化封装。不要为了单张 Card 引入另一套 JSON 框架。

### 4. 完善布局和资源

替换占位 TextView，补齐正式字符串、颜色、间距和图片资源，并遵循项目资源命名和多语言规则。

### 5. 执行 Gradle Sync 和编译

Gradle 配置更新后先执行 Sync，再编译目标模块和消费它的应用模块。这样才能同时验证：

- ViewBinding 是否生成；
- KSP 是否处理 Delegate 和 Parser；
- 应用级 Registry 是否聚合成功；
- Data Type 和模型是否存在跨模块冲突。

## 八、本地源码工程与普通业务工程的差异

Codegen 会识别当前工程是否包含 SmartAdapter 的三个源码模块：

```text
smartadapter
smartadapter-data-parser
smartadapter-ksp
```

如果存在，生成配置会使用本地 Project Dependency；如果不存在，则使用 Maven 坐标。

因此：

- 在 SmartAdapter 仓库内开发 Demo 时，不需要先发布本地制品；
- 在外部业务工程中使用时，需要保证仓库能够解析对应版本的 Maven 制品。

当前项目的 `1.0.0` 仍在 Changelog 中标记为 `Unreleased`。对外推广 Codegen 之前，需要先完成库、KSP Processor 和 Gradle Plugin 的制品发布，否则外部工程生成后无法正常解析依赖。

## 九、建议的团队使用流程

如果团队决定采用 Codegen，可以把流程固定为：

```text
确认服务端 Type 和字段
  -> 在目标 Feature 中运行 SmartAdapter Card 向导
  -> 完成模型、布局、绑定和 Parser
  -> Gradle Sync
  -> 编译目标模块与 App
  -> 运行动态模板场景
  -> 代码评审检查 Diff、事件和异常路径
```

评审时重点检查生成器无法决定的部分：

- Type 是否与服务端协议一致；
- 模型归属模块是否合理；
- Diff 身份是否稳定；
- Stable ID 是否满足全局唯一；
- 点击事件是否通过现有事件体系传递；
- Parser 是否复用项目序列化配置；
- 加载失败和未知模板是否能够安全降级。

## 十、使用边界

Codegen 能保证起点一致，但不能保证最终业务正确。

它不会自动完成：

- 产品交互和视觉设计；
- 服务端字段确认；
- Card 的真实数据绑定；
- JSON/Protobuf 解析策略；
- 稳定 ID 命名空间规划；
- 复杂事件和页面导航；
- 自动化测试与真机验证；
- Android Studio 新版本兼容性验证。

它也不会替代第三篇中的 KSP 和 Gradle 校验。Codegen 负责创建结构，编译期工具链负责验证注册关系，运行时核心负责展示与 Diff，三者职责不同。

## 十一、总结

SmartAdapter Codegen 最适合解决“标准 Card 第一次创建”的问题。

它的价值不只是生成三个文件，而是把 ViewBinding、注解、KSP、依赖和目录约定组合成一条确定路径，让开发者从正确结构开始，把精力放在模型、UI 和业务规则上。

但它仍然是固定模板：无法理解当前需求，也无法判断现有工程中哪一个 Card 最值得复用。随着 AI 编程能力成熟，代码生成的边界正在发生变化。

下一篇将正面讨论这个问题：AI 时代是否还需要 Codegen，以及如何把固定向导升级为“AI 理解需求 + Skill 约束流程 + KSP/Gradle 确定性校验”的新工作流。

---

本文已按 SmartAdapter 当前代码更新（校对日期：2026-09-27）。使用说明参考：

- [SmartAdapter Codegen README](../../tools/smartadapter-codegen-plugin/README.md)
- [SmartAdapter 中文 README](../../README_CN.md)
