# 账单确认弹窗接入记录 · 2026-11-27

## 本轮变更
- capture/AutoBookingService 在采集持久化成功后，把待确认记录与来源送到 capture/lib/BillPromptController。全局限频增加尾沿读取，读取时重新校验前台包，减少最终内容事件被丢弃。
- 原生 TYPE_ACCESSIBILITY_OVERLAY 底部确认卡，使用服务窗口，无普通悬浮窗权限。金额和来源优先、真实分类与账户 Spinner、记一笔/不记账/稍后处理。窗口 FLAG_SECURE；息屏和服务中断移除，不在锁屏展示。
- 队列容量 10，ID 去重；满队列不删除待确认。关闭清空展示队列，不执行账务操作；最近 500 个已展示 ID 存本地 SharedPreferences，不保存账单原文。记录淘汰或应用数据清理后旧待确认可能再次提示。
- 记账使用已有事务，按用户看到的 PendingTransaction 快照在服务与 Room 事务内比较，变化则拒绝入账。按钮忙状态防重复点击；失败保留窗口提示核对和重试。
- 拒绝使用 Room ignored_bills 表 SHA-256 指纹，写指纹与删除待确认原子提交。不修改余额。指纹仅做行级 trim/去空行；不承诺不同页面文本或金额相同就是同一笔。
- Room schema v1→v2 增加表并保留历史 schema，无 destructive fallback。主机 SQLite 对导出 schema 建表、执行迁移、校验列和合成余额冒烟通过，不替代 Android Room 迁移测试。

## 验收
- lintBoundaries：73 个 Kotlin 源文件，0 违规。
- 架构自测试：57/57；Debug 单测：63/63；Release 单测：63/63。
- Debug、Release lint：均 0 Error、5 Warning。依然存在继承的弃用/参数警告，未为了本任务改写无关业务。
- 分批构建最终命令：`sh scripts/build-minis.sh check assembleDebug assembleDebugAndroidTest -x :app:lintDebug -x :app:lintRelease --offline`，BUILD SUCCESSFUL。lint 两任务已先在独立 JVM 中实际成功；最初合并 lint 和编译曾 Metaspace OOM/超时，后拆分恢复。
- 设备测试已编译：拒绝持久化/失败回滚/过时账单快照/版本迁移均有回归用例；未运行设备测试。
- APK：`app/build/outputs/apk/debug/app-debug.apk`，19,891,565 字节。
- SHA256：`2a9a35f39f686ebd7ac1f8a888777fe2f7efe6244a4a6469b3649b3b8eac8a90`。
- APK ZIP 完整、v2 签名验证通过；名称轻记、包 app.ledger、入口 app.ledger.MainActivity。

## 真实设备仍待验收
1. 服务授权、目标应用详情识别、系统对无障碍浮窗显示策略。
2. 分类账户下拉、窄屏/横屏/大字体、TalkBack 焦点与系统返回手势。
3. 息屏、锁屏、撤销权限、服务重启、多个待确认顺序、保存过程中进程被杀。
4. 在隔离测试环境运行 Room v1→v2 迁移和事务设备回归。

## 与预览的差异
原型里的商户名是演示数据，现有解析器将整个原文用作描述，未实现可靠商户抽取，因此实际窗口不虚构商户。使用原生控件而不是 HTML 或 WebView，未承诺像素级复刻。没有提供浮窗独立开关，关闭无障碍服务会停用自动采集；已有待确认仍可应用内处理。

未安装、启动、访问真实数据库、提交或推送。修改前源码备份位于本轮工作区 ledger-bill-prompt/before.tar.gz。
