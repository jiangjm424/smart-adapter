# SmartAdapter Codegen

用于生成 SmartAdapter Card 相关代码的 Android Studio 插件。

插件会生成：

- 使用 `@SmartAdapterDelegate` 标记的 `ViewBindingDelegate`；
- Card 数据模型；
- 使用 `@SmartAdapterParser` 标记的 `DataParser`；
- 对应的 ViewBinding 布局文件。

## 生成安装包

在仓库根目录执行：

```shell
cd tools/smartadapter-codegen-plugin
./gradlew clean buildPlugin
```

安装包生成在：

```text
build/distributions/SmartAdapter Codegen-1.1.0.zip
```

安装包的名称和版本由 `gradle.properties` 中的 `pluginName` 和 `pluginVersion` 决定。当前插件支持的 IntelliJ Platform build 范围为 `221` 至 `253.*`，由 `pluginSinceBuild` 和 `pluginUntilBuild` 控制。

## 安装到 Android Studio

1. 打开 Android Studio 的 `Settings/Preferences`。
2. 进入 `Plugins`。
3. 点击齿轮按钮，选择 `Install Plugin from Disk...`。
4. 选择生成的 `SmartAdapter Codegen-1.1.0.zip`，不要解压。
5. 安装完成后重启 Android Studio。

如果 Android Studio 提示插件不兼容，需要调整 `gradle.properties` 中的平台版本和支持范围，然后重新生成安装包并验证。

## 使用 Card 模板

创建 Card 时，插件会通过 Android Studio 的 Gradle Model 自动配置目标模块：

- 开启 ViewBinding；
- 应用 SmartAdapter Gradle 插件；
- 根据项目 Kotlin 版本应用匹配的 KSP 插件；
- 添加 `smartadapter`、`smartadapter-data-parser`、`smartadapter-ksp` 和 ConstraintLayout 依赖。

在 SmartAdapter 源码工程内，模板会添加对应的本地模块依赖。其他工程使用 SmartAdapter Gradle 插件 `1.0.1`，运行库和 KSP 处理器使用 `1.0.0`。已有的插件和依赖不会重复添加，现有版本声明也不会被模板主动覆盖。配置完成后需要执行 Gradle Sync，并确保项目仓库可以解析对应的 SmartAdapter 产物。

在目标 Android 模块中打开 `File/New/Other/SmartAdapter Card`，或者右键模块源码目录后选择 `New/Other/SmartAdapter Card`。

按提示填写：

| 参数 | 说明 | 示例 |
| --- | --- | --- |
| Card Name | Card 类名前缀，不需要输入 `Card` 后缀 | `Main` |
| Layout Name | 布局资源名称 | `main_card_layout` |
| Data Model | Card 数据模型类名 | `MainDataModel` |
| Data Type | 与数据提供方约定的正整数类型 ID | `1001` |
| Package Name | 生成代码所在包名 | `com.example.card` |

完成向导后会生成：

```text
src/main/java/<package>/MainCard.kt
src/main/java/<package>/model/MainDataModel.kt
src/main/res/layout/main_card_layout.xml
```

`MainCard.kt` 中同时包含 Card 和对应的 Parser。生成后需要完成以下 TODO：

- 在 `onBindItem()` 中绑定 Card 数据；
- 在 `parse()` 中使用业务项目自己的序列化配置完成数据解析。

插件不会自动选择 Moshi、Gson 等 JSON 库，避免生成代码与业务项目的序列化方案冲突。
