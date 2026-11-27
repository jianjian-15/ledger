# 第一轮修复与验证记录

日期：2026-11-25（设备本地时间，UTC+08:00）。本轮目标是恢复可构建状态和可靠入账闭环，不代表生产发布或真机验收完成。

## 已修复

- 统一 domain.repository 契约、data.repository 实现和 Hilt 绑定；清除重复服务接口、原始交易模型及失效仓储实现，补齐实体注解/import、DAO 和类型转换器。
- 确认入账在同一个 Room 事务内：检查待确认记录 → 插入正式交易（冲突中止，不覆盖旧账）→ 更新钱包余额 → 删除待确认记录。失败回滚，重复确认不创建第二笔交易。
- 正式交易增删改同步维护账户余额；账户编辑采用初始余额差值，不用陈旧表单余额覆盖新入账；有关联交易的分类/账户禁止删除。
- 正式交易与待确认交易使用独立 ViewModel 和正确实体，Flow 持续刷新；分类和账户管理接入真实仓储，错误可见。待确认支持修改金额、描述及选择有效分类/账户。
- 金额解析不再拼接日期、时间和订单号；拒绝多金额歧义、零、负确认金额、非有限数及超过两位小数。非法规则正则不使处理崩溃，低优先级规则不再覆盖高优先级。
- 无障碍服务改为 Hilt 注入及生命周期协程；仅监听微信、支付宝、淘宝的明确交易详情，不自动确认，不打印账单原文。截断窗口不捕获；相同原文已入账后不重复捕获。
- 补齐主导航返回参数、资源、图标、无障碍用途说明、Compose 依赖、测试配置、Room schema 导出和校验固定版本的 Gradle Wrapper。
- 修复 30 天日期筛选整数溢出、旧版 Material3 无效参数和缺失导入；移除点击无效的分享占位入口。
- 账目不进入自动云备份；Android 12+ 设备间迁移保留数据库。未进行云同步或网络上传。

## 实际验证结果

| 验证 | 结果 |
|---|---|
| XML 结构、本地资源引用及顶层重复类型检查 | 通过 |
| 固定 ARM64 AAPT2 对 Android 34 的资源编译/链接 | 通过 |
| 主源码 Kotlin、Room KSP、Hilt Java 生成与编译 | 通过 |
| Gradle `testDebugUnitTest` | 11 项通过，0 失败，0 错误 |
| 独立核心 Kotlin 解析/规则/金额检查 | 23 项通过；部分与上项重叠，不累加成独立覆盖数 |
| Gradle `assembleDebug` | 通过 |
| Gradle `assembleDebugAndroidTest` | 通过；只构建设备测试包，未执行设备测试 |
| APK ZIP 完整性、包名与启动 Activity | 通过 |
| APK 签名验证 | 通过，Debug APK Signature Scheme v2 |
| 安装、启动、视觉验收、第三方账单捕获及设备 Room 事务测试 | 未执行 |

最终使用交付的手机构建脚本复跑以上三个 Gradle 任务：`BUILD SUCCESSFUL`。实际单元测试记录为 `app/build/test-results/testDebugUnitTest/TEST-*.xml`。

## 构建产物

- 应用：`app/build/outputs/apk/debug/app-debug.apk`
- 设备测试包：`app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`
- 包名：`com.example.autobooking`；版本 `1.0` / versionCode `1`；最低 API 26，target/compile API 34。
- 应用字节数：`19628241`。
- 应用 SHA-256：`f350c31b262c5a70747c4ef1022f268caad99829b3f2951b2568534057f32713`。
- 当前为本地 Debug 签名，非发布签名。没有安装或覆盖设备已有应用。

## 复现

普通开发电脑：JDK 17、Android SDK 34，执行：

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
```

本机 Minis / ARM64 Alpine 已配置 `/opt/android-sdk`、JDK 17 和固定 Gradle 8.2.1，可执行：

```sh
sh scripts/build-minis.sh testDebugUnitTest assembleDebug assembleDebugAndroidTest
```

`build-minis.sh` 仅配置当前进程：单 worker、1 GiB 堆、原生 AAPT2 路径，并精确匹配 JVM 参数绕开 Gradle 8.2.1 在 Alpine ARM64 的文件监听 native 崩溃。不修改项目全局 JVM 设置，不安装工具或应用；它依赖本机已准备的工具。

## 尚需验收 / 已知边界

1. 新增 9 项内存 Room 设备测试，覆盖确认、并发重复、写入冲突、删除失败回滚、持久化去重、余额一致性等；测试 APK 已编译，实际运行需经授权的测试设备。
2. 无障碍真实适配取决于第三方界面，当前保守识别微信/支付宝/淘宝明确交易详情；未声称所有账单页面可捕获。首次使用需先建立分类和账户，再自愿开启系统无障碍服务。
3. 无稳定订单 ID 的不同原文不能保证识别为同一笔，未自动合并同金额商户记录。
4. 保留数据库名称、version 1 及原有列类型，移除破坏性迁移回退。缺少历史实际数据库/schema，不能证明所有旧安装 schema 兼容；如旧库校验不一致应保留数据并制定迁移，不卸载、不清库解决。
5. 统计图表、导出、规则编辑页及完整设置不是本轮交付范围；旧完成度文档不作为验收依据。
6. 构建仍有 Compose 旧图标/Divider 弃用等非致命警告。SDK platform-tools 许可/缺失提示与本地 Bionic tzdata 警告未阻止本次构建，不等于设备调试能力已验证。

## 备份与数据保护

修复前源码备份位于本次会话工作区 `autobooking-repair/source-before-20261125.tar.gz`，附原始 SHA-256 清单。备份排除了构建缓存及 `.operit`，未读取或修改任何实际账目数据库。没有接受/删除旧应用数据，没有安装、启动或开启无障碍服务。

ARM64 AAPT2 仅为本机固定哈希工具依赖，未随项目重新分发。来源为 `Sou6900/aapt2---linux-arm64` 固定提交 `00b3f95e6858517f1fa1b7aa9b76509cbca027dc`，SHA-256 `b7410d29c2925daf7fb82f701fdd10cf87397687801137385b01b958ada52e5f`，上游未声明许可证。Gradle Wrapper 官方 JAR 校验值和发行包校验均已核实。
