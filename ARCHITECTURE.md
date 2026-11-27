# 深模块门禁

包布局与四项规则见 [packages/README.md](app/src/main/java/app/ledger/packages/README.md)。本项目是 Kotlin/Android，使用 Kotlin PSI 架构检查，不安装无关的 TypeScript/dependency-cruiser 工具。

## 运行

```sh
./gradlew lintBoundaries
./gradlew :architecture-tests:check  # 规则 + 57 项门禁自测试
./gradlew check                     # 应用单测/lint + 架构门禁
```

本机 ARM64 Alpine 用 `sh scripts/build-minis.sh <tasks>`；完整验收可执行 `sh scripts/verify-minis.sh`。两批 Gradle 进程避免单进程同时 lint、编译两个变体及设备测试导致 metaspace 耗尽。

`architecture-tests` 是独立 Java/JUnit Gradle 工具模块，依赖固定的 `kotlin-compiler-embeddable:1.9.22`。入口为 `boundaries.BoundaryCheck check <repository-root>`，规则仅由 `architecture.properties` 的模块根驱动，不按业务模块逐个列白名单。业务源码没有拆成多个 Gradle 模块，此门禁提供源码约定强制，而非编译器物理隔离。

## 发现与诊断

- 自动发现 `src/<sourceSet>/java`、`src/<sourceSet>/kotlin`，覆盖 main/debug/release/test/androidTest 等源集，以及外部 MainActivity/Application；自定义根须显式配置 `extraSourceRoots`。
- 所有 Kotlin package 声明必须匹配源码根下实际路径，防止把内部文件伪装成入口。项目命名空间的 wildcard import 直接拒绝；外部库通配导入不受影响。软链接源码/目录明确拒绝。
- 检查 import、alias、嵌套类型/成员、PSI 中的完全限定引用及同 package 未限定声明；注释和普通字符串不当成引用，模板中的实际表达式参与检查。
- `entry-point-boundary` 拒绝跨包/外部深层导入；`tests-through-entrypoints` 拒绝测试直取任意包实现；`main-file-cycle` 检查生产文件环；`logical-module-cycle` 检查不同文件形成的跨模块环。
- 任意子目录默认私有，不限定名字叫 lib。测试仅可访问本包 tests 夹具，不能借用别包夹具。测试源集入口也需经公开面，debug 内存测试工厂因此放在 debug 根入口，而非 androidTest 内部。
- 项目命名空间中无法索引的显式引用、错误语法/布局、Java 业务源、缺配置/无源码都失败。若未来需要 Java，先补 AST 支持，不能直接静默跳过。生成类例外只可精确列单个类，不能开放整个 namespace。

## 能力边界

这是 **syntax-based PSI 检查**，不是 Kotlin 编译器符号绑定。局部遮蔽、推断类型、隐式 receiver、重载、扩展调用及生成代码的语义依赖不能完整解析；同名声明会保守连边。反射字符串不解析。各源集合并检查可能对互斥 variant 保守误报。不能声称它能防止所有语义绕过；仍必须同时编译和测试。未来要求更强隔离时使用真正 Gradle 模块或 compiler analysis。

不检查业务层依赖方向，层次约束是另外一项设计。规则不会保证运行时正确、界面可用、数据库迁移或无障碍识别成功。

## 本次实测

真实工程 58 个 Kotlin 源文件门禁通过。对 `example/tests/ExampleTest.kt` 临时加入 `example.lib.normalizedName` 深层 import 后，出现 `tests-through-entrypoints` 且退出非零；恢复后再次通过。未留下注入违规。57 项门禁自测试全部通过（测试临时目录位于主机文件系统，避免 Android 共享目录不支持符号链接）。最终结果见 MERGE_NOTES.md。
