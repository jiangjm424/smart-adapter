# 告别手工注册：SmartAdapter 的 KSP 与跨模块动态模板实践

单模块时，手工 `register()` 几张 Card 很清楚。可当业务拆成十几个 Feature，新增一张卡片还要去 App 模块改总注册表，这就像每开一家分店，都要回总部手改一次花名册。

更麻烦的是，重复模型和重复服务端 Type 往往要等到页面真正运行才暴露。本文会从这两个问题出发，看 SmartAdapter 如何用 KSP 记录模块事实，再用 Gradle 完成跨模块聚合和冲突检查。

系列导航：[核心架构与 Diff 机制](01_模型即ViewType_SmartAdapter核心架构与Diff机制.md) · [复杂列表状态如何外置](02_复杂列表状态如何外置_选择树手势与吸顶设计.md) · 本文 · [Android Studio Codegen](04_把Card开发流程装进AndroidStudio_SmartAdapterCodegen插件实践.md) · [AI 时代的 Codegen 与 Skill](05_AI时代还需要Codegen吗_从固定模板到SmartAdapterSkill.md) · [SmartAdapter × Paging 3](06_让Paging成为可选能力_SmartAdapter扩展模块与Builder演进.md)

## 一、先搞懂：手工注册为什么会成为跨模块问题

在单模块页面中，手工注册 Delegate 非常清楚：

```kotlin
val adapter = ISmartAdapter.Builder.with(context)
    .register(UserCard())
    .register(ProductCard())
    .register(SectionCard())
    .build()
```

当工程拆成多个 Feature 后，问题会发生变化。

假设列表页面需要展示：

- `feature-user` 提供的用户卡片；
- `feature-content` 提供的文章卡片；
- `feature-commerce` 提供的商品卡片；
- App 模块自己的运营卡片。

应用模块必须知道所有 Card 的具体类名，并在某个集中入口逐一注册。新增 Feature 或移动 Card 时，还要同步修改这个入口。

更隐蔽的问题是冲突：

- 两个模块可能为同一个模型注册不同 Delegate；
- 两个动态模板可能使用相同的服务端 Type ID；
- 冲突直到特定列表真正运行时才暴露。

这已经不是 Adapter API 能独立解决的问题，而是一个构建期依赖聚合问题。

## 二、SmartAdapter 的两阶段方案

SmartAdapter 没有在运行时扫描 Classpath，而是把自动注册拆成两层：

1. **KSP 处理模块内部声明**：生成 Registrar 和描述文件；
2. **Gradle 插件聚合模块依赖**：读取所有描述文件，校验冲突并生成应用入口。

```mermaid
flowchart TD
    Source[@SmartAdapterDelegate / @SmartAdapterParser] --> KSP[KSP Processor]
    KSP --> Registrar[模块级 Registrar]
    KSP --> Metadata[META-INF 元数据]
    Metadata --> Plugin[Gradle Plugin 扫描 JAR/AAR]
    Plugin --> Verify{跨模块是否冲突}
    Verify -- 冲突 --> Failure[构建失败并报告来源]
    Verify -- 无冲突 --> Loader[生成应用级 Loader]
    Loader --> Runtime[运行时直接调用 Registrar]
```

这个方案的目标是同时满足：

- 业务模块只声明自己的 Card 和 Parser；
- 应用自动聚合传递依赖；
- 重复注册在构建阶段失败；
- 运行时不使用反射或 ServiceLoader 扫描；
- 最终生成的注册调用可以直接阅读和调试。

## 三、Delegate 自动注册

业务只需要给普通 Delegate 添加注解：

```kotlin
@SmartAdapterDelegate
class UserCard : ViewBindingDelegate<User, UserCardBinding>() {
    // ...
}
```

KSP Processor 会解析 Delegate 最终对应的模型类型，并验证声明是否合法。

### 编译期验证规则

带注解的 Delegate 必须满足：

- 是具体 Class，不能是接口或抽象类；
- 不能是 private 或 inner Class；
- 不能带未解析的泛型参数；
- 必须最终继承 `ItemViewDelegate`；
- 模型类型必须是具体类型；
- 必须存在可调用的无参构造方式；
- 同一模块不能为同一个模型声明多个自动注册 Delegate。

这些限制并不是 KSP 的偶然约束，而是为了让生成代码可以直接实例化 Delegate：

```kotlin
public class SmartAdapterDelegateRootXXXX : IDelegateRegistrar {
    override fun register(builder: ISmartAdapter.Builder) {
        builder.register(UserCard())
        builder.register(ProductCard())
    }
}
```

如果 Delegate 需要运行时参数，例如页面专属回调、选择 Controller 或埋点对象，就不适合自动注册，应该继续由页面显式创建和注册。

### 为什么特殊 Delegate 仍建议显式配置

吸顶、Empty、Loading 和 Error 通常带有页面语义：

- 哪一种模型需要吸顶；
- 空数据使用哪一种样式；
- 重试事件交给谁处理；
- 页面是否允许稳定 ID。

这些不是单纯“发现一个 Card 类”就能决定的，因此保留在 Builder 中显式配置，反而更容易阅读。

## 四、KSP 为什么还要生成元数据

模块内 Registrar 解决了“这个模块有哪些 Delegate”，但应用模块仍然不知道依赖图中生成了哪些 Registrar。

KSP 因此还会在产物中写入属性文件：

```text
META-INF/smartadapter/delegates/<registrar>.properties
```

内容类似：

```properties
module=:feature-user
registrar=jm.droid.lib.smartadapter.generated.SmartAdapterDelegateRootXXXX
delegate.0=com.example.user.UserCard
model.0=com.example.user.User
```

元数据的作用不是在运行时读取，而是给 Gradle 插件提供稳定的模块描述。

相对于只记录 Registrar 类名，它额外保留了模型和 Delegate 对应关系，因此 Gradle 插件可以在生成 Loader 前判断不同模块是否注册了相同模型。

## 五、Gradle 插件如何跨模块聚合

SmartAdapter Gradle 插件会接入 Android Variant API，为每个构建变体注册生成和校验任务。

它读取 Variant 的 Runtime Classpath，并处理：

- 目录形式的编译产物；
- JAR 中的 `META-INF/smartadapter`；
- AAR 自身以及 AAR 内嵌 JAR 中的元数据。

对于 Library 模块，插件生成当前模块的注册函数；对于 Application 模块，则聚合 App 自身和所有依赖模块。

最终使用方式是：

```kotlin
val adapter = ISmartAdapter.Builder.with(context)
    .registerAllGeneratedDelegates()
    .build()
```

生成代码本质上仍然是直接调用：

```kotlin
public object AllGeneratedDelegateLoader {
    @JvmStatic
    public fun load(builder: ISmartAdapter.Builder) {
        FeatureUserRegistrar().register(builder)
        FeatureContentRegistrar().register(builder)
        AppRegistrar().register(builder)
    }
}
```

这与运行时反射相比有几个优势：

- 没有扫描和反射实例化成本；
- R8/ProGuard 不需要为反射入口增加额外 Keep 规则；
- 生成代码可跳转、可调试；
- 缺失类会在编译阶段暴露；
- Registrar 顺序是确定的。

## 六、重复模型为什么应该让构建失败

假设两个模块都声明：

```text
User -> UserCardA
User -> UserCardB
```

运行时 Builder 的语义是后注册覆盖前注册。如果跨模块自动聚合也沿用这个规则，最终使用哪个 Delegate 就会依赖依赖遍历顺序，问题非常隐蔽。

Gradle 插件选择在应用构建阶段直接失败，并输出：

```text
Duplicate SmartAdapter delegate model com.example.User:
 - :feature-a -> com.example.UserCardA (...metadata origin...)
 - :feature-b -> com.example.UserCardB (...metadata origin...)
```

自动注册系统不应该静默决定业务冲突。它的职责是发现冲突，让开发者明确选择唯一归属。

如果同一个模型在不同页面确实需要不同 UI，更合适的方案是：

- 使用不同的页面模型类型；或
- 不使用全局自动注册，在页面中显式注册需要的 Delegate。

## 七、从 Card 注册扩展到动态模板 Parser

服务端动态页面通常返回：

```json
[
  {
    "type": 1001,
    "data": {
      "id": 1,
      "title": "推荐内容"
    }
  }
]
```

Adapter 无法直接绑定未经类型化的 `data`。在进入 SmartAdapter 之前，需要先把 Payload 变成具体业务模型。

`smartadapter-data-parser` 提供了一个很小的抽象：

```kotlin
interface DataParser<T : Any> {
    fun parse(data: Any): T
}
```

业务可以自行选择序列化方案：

```kotlin
@SmartAdapterParser(type = 1001)
object UserTemplateParser : DataParser<User> {
    private val adapter = moshi.adapter(User::class.java)

    override fun parse(data: Any): User {
        return requireNotNull(adapter.fromJsonValue(data))
    }
}
```

`DataParserManager` 只负责按 Type 路由：

```kotlin
val parser = parsers[type]
    ?: throw DataParseException(...)

return parser.parse(data)
```

它不依赖 Moshi、Gson 或 Wire，也不理解具体协议字段。

这种边界可以避免列表库绑定业务项目的 JSON 技术选型。

## 八、Parser 的编译期生成与冲突检查

`@SmartAdapterParser` 与 Delegate 使用相似流程：

1. KSP 检查注解类型必须大于 0；
2. 验证目标是实现 `DataParser` 的 Class 或 Object；
3. Class 必须可以无参实例化；
4. 模块内 Type 重复时直接报告错误；
5. 生成 `DataParserRegistrar`；
6. 写入 `META-INF/smartadapter/parsers` 元数据；
7. Application Gradle 插件扫描全部依赖并校验全局 Type 冲突；
8. 生成 `registerGeneratedParsers()`。

应用最终只需要：

```kotlin
val manager = DataParserManager.builder()
    .registerGeneratedParsers()
    .build()
```

构建完成后的 Manager 持有一份不可变 Parser Map。后续修改 Builder 不会影响已经构建的 Manager。

### 为什么 Type 冲突必须是全应用检查

服务端 Type 是协议的一部分，不属于某个客户端模块的私有命名空间。

两个 Feature 各自在模块内使用 `1001`，单独编译都没有问题；只有它们同时进入一个应用时才产生冲突。因此最终校验必须发生在 Application Variant 聚合依赖之后。

## 九、一条完整的动态首页链路

动态首页把整个系统串了起来：

```mermaid
sequenceDiagram
    participant Server as 服务端
    participant Manager as DataParserManager
    participant Parser as 业务 Parser
    participant Adapter as SmartAdapter
    participant Delegate as Card Delegate
    participant UI as RecyclerView

    Server-->>Manager: List<type, data>
    Manager->>Parser: 按 type 路由 data
    Parser-->>Manager: HomeHero / Notice / Article
    Manager-->>Adapter: 具体模型列表
    Adapter->>Delegate: 按模型 Class 路由
    Delegate-->>UI: 创建并绑定 ViewHolder
```

这条链路中，每层只有一个路由职责：

```text
服务端 type -> DataParser -> 业务模型 Class -> Delegate -> View
```

Parser 负责协议转换，Delegate 负责 UI，SmartAdapter 负责列表快照与 Diff。

### 未知模板如何失败

如果服务端返回未注册 Type，`DataParserManager` 会抛出 `DataParseException`，其中包含：

- 未知 Type；
- 批量 Payload 中的索引；
- 原始解析异常作为 Cause。

页面可以在 RecyclerView 绑定之前捕获异常并展示错误卡片。相比把原始 Map 一直传到 Delegate 中再临时判断，这种失败位置更早，诊断信息也更明确。

## 十、最小接入配置

每个声明自动注册 Delegate 或 Parser 的 Android 模块都需要启用 KSP 和 SmartAdapter 插件：

```kotlin
plugins {
    id("com.google.devtools.ksp") version "1.9.24-1.0.20"
    id("io.github.jiangjm424.smartadapter") version "1.0.1"
}

dependencies {
    implementation("io.github.jiangjm424:smartadapter:1.0.0")
    implementation("io.github.jiangjm424:smartadapter-data-parser:1.0.0")
    ksp("io.github.jiangjm424:smartadapter-ksp:1.0.0")
}
```

应用代码再调用生成入口：

```kotlin
val smartAdapter = ISmartAdapter.Builder.with(context)
    .registerAllGeneratedDelegates()
    .build()

val parserManager = DataParserManager.builder()
    .registerGeneratedParsers()
    .build()
```

Gradle 插件使用 `1.0.1`，运行库和 KSP 处理器使用 `1.0.0`。公共仓库尚未提供这些版本时，可执行 `publish_local.sh` 发布到本地，并在消费项目的插件仓库和依赖仓库中配置 `mavenLocal()`。

## 十一、这套工具链的代价

编译期自动化减少了运行时复杂度，但也带来新的工程成本。

### 1. 所有声明模块都必须正确应用插件

只加注解但没有运行 KSP，不会生成 Registrar；只运行 KSP 但没有应用聚合插件，也不会生成易用的模块或应用入口。

### 2. KSP、Kotlin 与 AGP 版本需要匹配

Processor 和 Gradle 插件分别依赖 KSP API、KSP Gradle Plugin 与 Android Variant API。升级 Kotlin 或 AGP 时，需要把生成链路作为完整组合进行验证。

### 3. 无参构造限制并不适合所有 Delegate

自动注册适合无状态或依赖可从绑定上下文获取的 Card。强依赖页面对象的 Delegate 应继续显式创建，而不是为了迎合生成器引入全局 Service Locator。

### 4. 构建逻辑本身需要测试

当前仓库已经实现了元数据读取、JAR/AAR 扫描和冲突诊断，但缺少有效的 Gradle TestKit 回归测试。

正式发布前应优先验证：

- 单模块和多模块注册；
- Library 传递依赖聚合；
- AAR 内嵌 JAR 元数据读取；
- 重复模型和重复 Type 的错误信息；
- 没有任何注解时生成空 Loader；
- Debug/Release 等不同 Variant 的隔离；
- Kotlin、KSP、AGP 升级兼容性。

## 十二、为什么不直接用运行时反射

如果只追求“自动发现”，反射扫描看起来更简单。但它会把很多错误留到运行时：

- 类可能被混淆或裁剪；
- 构造方法可能不可访问；
- 重复注册顺序不透明；
- 启动时需要扫描和实例化；
- 只有运行到某个页面才发现缺失注册。

SmartAdapter 的取舍是让构建链路更复杂一点，换取运行时更简单、错误更早、生成结果更透明。

这也符合整个库的总体方向：

> 能在编译期确定的关系，不留到运行时猜测。

## 十三、总结

SmartAdapter 的自动注册并不是一个孤立的 KSP Demo，而是一条完整工程链路：

```text
业务注解
  -> KSP 校验并生成模块 Registrar
  -> 元数据进入 JAR/AAR
  -> Gradle 插件聚合应用依赖
  -> 构建期检查模型和 Type 冲突
  -> 生成直接注册调用
  -> 运行时只消费最终 Registry
```

动态模板则在这条链路上增加了另一层映射：服务端 Type 先转换为业务模型，再复用 SmartAdapter 原有的模型类型路由。

最终，Card、Parser 和 Feature 可以各自在自己的模块演进，应用不需要维护一份不断膨胀的手工注册清单；同时，冲突也不会被静默覆盖，而是在构建阶段给出明确来源。

这套方案最值得复用的不是某个注解，而是分层方法：模块内部由代码生成器描述事实，跨模块关系由构建系统聚合，运行时只保留最小执行路径。

到这里，Card 和 Parser 已经可以自动注册，但创建一套符合约定的新 Card 仍然包含不少重复操作。下一篇会把这段“最后一公里”独立展开，介绍 SmartAdapter Codegen 如何通过 Android Studio Wizard 生成文件并自动补齐 Gradle 配置。

---

本文已按 SmartAdapter 当前代码更新（校对日期：2026-09-27）。相关源码：

- [SmartAdapterDelegateProcessorProvider.kt](../../smartadapter-ksp/src/main/kotlin/jm/droid/lib/smartadapter/ksp/SmartAdapterDelegateProcessorProvider.kt)
- [SmartAdapterParserProcessorProvider.kt](../../smartadapter-ksp/src/main/kotlin/jm/droid/lib/smartadapter/ksp/SmartAdapterParserProcessorProvider.kt)
- [SmartAdapterRegistryPlugin.kt](../../smartadapter-gradle-plugin/src/main/kotlin/jm/droid/lib/smartadapter/gradle/SmartAdapterRegistryPlugin.kt)
- [DataParserManager.kt](../../smartadapter-data-parser/src/main/java/jm/droid/lib/smartadapter/parser/DataParserManager.kt)
