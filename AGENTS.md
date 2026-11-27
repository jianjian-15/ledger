# 轻记工作约定

- Packages are deep modules: read [packages/README.md](app/src/main/java/app/ledger/packages/README.md) before adding or importing one.
- 这是 `auto-booking` 基底与 `jizhang` 手工记账能力整合的新工程；不得在未授权时改写同级两个原工程。
- 不访问真实账本或私自安装/卸载 App。测试使用纯内存数据或 Room 内存库；绝不以删除数据处理签名/迁移冲突。
- 运行 `lintBoundaries`、`check`、`assembleDebug`、`assembleDebugAndroidTest`；设备测试未运行就明确标注，编译通过不等于真机通过。
- 金额当前持久化仍为旧版 Double。不要声称全链路整数金额；纯汇总使用 BigDecimal，写入仍由统一仓储事务校验。
- 手工与自动写入使用同一套仓储/Room 事务。编辑保留记录 ID、发生时间、来源和创建时间，除非用户明确修改。
- 不加入凭据、签名私钥、真实数据库或本机工具二进制。不要自动提交、推送或发布。
- 本机可用 `sh scripts/build-minis.sh <tasks>`，不要随意升级已验证的 Gradle/AGP/Kotlin/Compose 版本矩阵。
- 继承的早期技术文档只是历史资料；当前能力与验证以 README.md、MERGE_NOTES.md 及实际构建日志为准。
