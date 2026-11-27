# Kotlin 深模块约定

```text
packages/
  ledger/
    LedgerSummary.kt       # 根文件：公开入口，可有多个
    lib/                   # 私有实现
  example/
    Example.kt             # 可复制或删除的示例入口
    lib/Names.kt
# 测试放对应 sourceSet：
app/src/test/java/app/ledger/packages/example/tests/ExampleTest.kt
```

1. **只通过入口跨模块访问**：一个模块是 `packages/` 下的一级目录，其根 `.kt` 文件都是入口。外部应用代码和其他模块不得依赖任何子目录；不仅 `lib/`，任意新子目录也默认私有。不要通过扩大白名单逃避检查。

2. **模块内部自由**：非测试实现可以依赖本模块的根文件和内部文件。公开面应小于实现，不要把实现类移动到根目录只为消除错误。存储模块通过 `Storage.open()` 返回仓储契约，不把 DAO 暴露给 UI；处理模块通过工厂提供服务。

3. **测试走入口**：`<module>/tests/` 只使用各模块根入口及自身 tests 下的夹具，不能访问任何模块内部，也不能借用别的模块的测试夹具。设备测试用 debug 源集中的 `storage/StorageTestHarness.kt` 根入口创建全新内存库，正式 release 不包含该入口，不访问生产数据库。

4. **禁止循环**：文件依赖及跨逻辑模块依赖都应无循环。分层策略与深模块规则是两回事；本工程方向为 model → contracts → storage/processing → wiring，UI 依赖契约和统计入口，wiring 负责装配，不要让 model 引用 UI。

不要创建把整个子树重新导出的“大桶”入口。一个模块可以有多个小入口（例如接口、解析器和构造工厂），而不是一个无限扩张的 index 文件。Kotlin `internal` 仅在 Gradle module 级有效，不能代替这里的源码边界门禁。

在仓库根运行 `./gradlew lintBoundaries`；`./gradlew check` 和 `./gradlew :app:check` 同样包含该门禁。在本机 ARM64 Alpine 运行 `sh scripts/build-minis.sh lintBoundaries`。示例包的测试是规则验证用的模板，可复制或连同其测试删除。具体能力和语法检查的局限见根目录 `ARCHITECTURE.md`。
