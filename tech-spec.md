# 自动记账App 技术规格书 (Technical Specification)

## 问题陈述

用户需要一个本地的自动记账Android应用，主要解决以下问题：
1. 手动记账繁琐，希望从账单短信/通知中自动捕获交易
2. 需要智能分类交易到预设的消费类别
3. 支持多种支付方式（花呗、支付宝余额、微信支付等）
4. 需要完全离线运行，保护隐私

## 解决方案

构建一个基于Android原生（Kotlin + Jetpack Compose）的本地记账应用，通过无障碍服务读取账单界面信息，结合规则引擎智能分类，并提供便捷的手动确认和支付方式选择界面。

## 用户故事

### 核心功能
1. 作为记账用户，我希望在账单App界面查看时自动捕获交易信息，这样就不需要手动录入每一笔消费
2. 作为用户，我希望应用自动识别并分类交易到预设类别，减少分类的麻烦
3. 作为用户，我希望每笔交易都能选择不同的支付方式（花呗、支付宝、微信等），这样能清楚知道每笔消费的支付渠道
4. 作为用户，我希望确认系统建议的交易和分类，确保数据准确性
5. 作为用户，我希望查看按类别统计的消费报告，了解消费去向
6. 作为用户，我希望查看各支付账户的余额和交易历史，管理个人财务
7. 作为用户，我希望自定义消费类别和分类规则，使记账更符合个人习惯

### 类别管理
8. 作为用户，我希望管理多级消费类别（如餐饮→早餐/午餐/晚餐），保持分类清晰
9. 作为用户，我希望查看当前应用的消费类别结构，快速选择分类

### 支付账户管理
10. 作为用户，我希望添加、删除和编辑支付账户，管理多种支付方式
11. 作为用户，我希望给支付账户设置图标和颜色，直观区分不同账户
12. 作为用户，我希望设置默认支付账户，快速选择

### 无障碍服务
13. 作为用户，我希望指定监控哪些App的账单界面，实现定向捕获
14. 作为用户，我希望调整无障碍服务的扫描频率和灵敏度，平衡性能与实用性
15. 作为用户，我希望在捕获新交易时收到通知，及时确认

### 数据管理
16. 作为用户，我希望在本地查看所有历史记录，不受网络限制
17. 作为用户，我希望导出记账数据（CSV/Excel），用于备份或其他用途
18. 作为用户，我希望定期清理旧数据，控制应用体积

## 技术决策

### 1. 技术栈选择

**语言**: Kotlin
- Android官方首选语言
- 函数式编程特性，代码简洁安全

**UI框架**: Jetpack Compose
- 声明式UI，开发效率高
- 与Kotlin无缝集成
- Google官方推荐

**架构**: MVVM + Clean Architecture
- 清晰的分层，职责明确
- 易于测试和维护
- 支持渐进式开发

**数据库**: Room (SQLite)
- 类型安全的SQL ORM
- 易于集成和查询
- 支持Type Converter

**异步处理**: Kotlin Coroutines + Flow
- 简化的并发编程
- 响应式数据流
- 强大的取消和错误处理

**依赖注入**: Hilt
- Android框架原生支持
- 简化依赖管理
- 提升测试能力

### 2. 数据模型设计 (基于领域模型)

#### 核心实体

**Transaction (交易)**
```kotlin
@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey val id: UUID,
    val amount: Double,
    val type: TxType,
    val categoryId: UUID,
    val walletId: UUID,
    val description: String,
    val timestamp: Long,
    val rawSource: String,
    val confidenceScore: Float,
    val isAutoClassified: Boolean,
    val isVerified: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)
```

**Category (类别)**
```kotlin
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey val id: UUID,
    val name: String,
    val type: CategoryType,
    val parentCategoryId: UUID?,
    val icon: String,
    val color: String,
    val sortingOrder: Int,
    val isDefault: Boolean,
    val isCustom: Boolean
)
```

**Wallet (支付账户)**
```kotlin
@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey val id: UUID,
    val name: String,
    val type: WalletType,
    val icon: String,
    val color: String,
    val balance: Double,
    val isDefault: Boolean,
    val isCustom: Boolean,
    val sortingOrder: Int
)
```

**PendingTransaction (待确认交易)**
```kotlin
@Entity(tableName = "pending_transactions")
data class PendingTransaction(
    @PrimaryKey val id: UUID,
    val rawData: String,
    val extractedAmount: String,
    val extractedDate: Long,
    val extractedDescription: String,
    val suggestedCategoryId: UUID,
    val suggestedWalletId: UUID,
    val confidenceScore: Float,
    val capturedTime: Long,
    val isStarred: Boolean,
    val hasLink: Boolean
)
```

**ClassificationRule (分类规则)**
```kotlin
@Entity(tableName = "classification_rules")
data class ClassificationRule(
    @PrimaryKey val id: UUID,
    val pattern: String,
    val patternType: RulePattern,
    val targetCategoryId: UUID,
    val targetWalletIds: List<UUID>,
    val priority: Int,
    val enabled: Boolean,
    val description: String,
    val createdAt: Long,
    val lastUpdated: Long,
    val matchCount: Int,
    val accuracy: Float
)
```

#### Room数据库结构

- **transactions**: 交易记录表
- **categories**: 类别表（递归结构，支持多级分类）
- **wallets**: 支付账户表
- **pending_transactions**: 待确认交易表
- **classification_rules**: 分类规则表
- **app_config**: 应用配置表（无障碍服务配置等）
- **category_wallet_rules**: 类别 - 钱包关联规则表

### 3. Repository设计

**TransactionRepository**: 负责交易的CRUD操作
- 保存、查询、更新、删除交易
- 支持按时间、类别、支付方式筛选
- 提供聚合统计接口

**CategoryRepository**: 负责类别管理
- CRUD操作，支持层级结构查询
- 提供类别嵌套数据加载
- 批量导入默认类别

**WalletRepository**: 负责支付账户管理
- CRUD操作
- 默认账户管理
- 余额更新（仅本地）

**ClassificationRuleRepository**: 分类规则管理
- 规则CRUD操作
- 规则优先级查询
- 规则匹配统计更新

**PendingTransactionRepository**: 待确认交易临时存储
- 快速保存捕获数据
- 临时存储和查询
- 自动过期清理

**AccessibilityConfigRepository**: 无障碍服务配置
- 保存服务配置
- 监控App列表管理
- 扫描频率设置

### 4. 核心接口设计

**ClassificationService**:
```kotlin
interface ClassificationService {
    fun classify(pendingTransaction: PendingTransaction): ClassifiedTransaction
    fun prioritizeRules(): List<ClassificationRule>
    fun isIdentical(text1: String, text2: String): Boolean
    fun calculateConfidence(rule: ClassificationRule, matchDetails: MatchDetails): Double
}
```

**AccessibilityService**:
```kotlin
class AutoBookingService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    
    private fun processEvent(event: AccessibilityEvent) {
        // 提取账单信息
        val text = event.text.toString()
        // 解析金额和描述
        val extractedData = extractTransactionData(text)
        // 保存待确认交易
        savePending(extractedData)
        // 发送通知
        sendNotification(extractedData)
    }
}
```

**TransactionService**:
```kotlin
interface TransactionService {
    suspend fun addTransaction(transaction: Transaction): Either<Error, BigInt>
    suspend fun updateTransaction(transaction: Transaction): Either<Error, Unit>
    suspend fun deleteTransaction(id: UUID): Either<Error, Unit>
    fun getTransactions(filter: TransactionFilter, behaviour: Behaviour = DEFAULT): Flow<List<Transaction>>
    suspend fun confirmPendingTransaction(pendingId: UUID): Either<Error, Transaction>
}
```

### 5. UI/UX设计决策

**页面结构**:
- **首页**: 交易列表（按时间倒序）+ 快速添加按钮
- **添加页面**: 手动输入交易表单
- **待确认页面**: 系统捕获的交易待确认
- **类别管理**: 多级类别浏览和编辑
- **支付账户**: 支付账户管理
- **统计页面**: 按类别/时间统计图表
- **设置**: 应用配置、数据管理

**UI组件**:
- 使用Jetpack Compose Material Design 3
- 响应式设计，支持不同屏幕尺寸
- 深色/浅色模式支持
- 主题颜色自定义

**交互设计**:
- 侧边抽屉导航
- 下拉刷新
- 长按操作菜单
- 滑动删除
- 空状态提示

### 6. 无障碍服务实现细节

**权限配置**:
- `ACCESSIBILITY_SERVICE`: 系统无障碍权限
- `FOREGROUND_SERVICE`: 后台服务
- `POST_NOTIFICATIONS`: 通知权限

**服务生命周期**:
- 应用启动时自动启动服务
- 后台运行，监控指定App
- 捕获到变化时提取信息
- 发送通知提醒用户确认

**安全性**
- 仅读取选定App的界面
- 敏感信息提取后脱敏
- 数据完全本地存储

### 7. 分类规则引擎设计

**规则匹配顺序**:
1. 按优先级排序规则
2. 依次匹配每个规则
3. 返回第一个匹配的规则
4. 无匹配时标记为"其他"

**匹配规则**:
- **CONTAINS**: 包含关键词
- **EXACT**: 精确匹配
- **REGEX**: 正则表达式
- **RANGE**: 金额范围
- **WEIGHTS**: 权重加权
- **SEMANTIC**: 语义分析（预留）

**置信度计算**:
- 关键词匹配: 权重分 + 数量权重
- 精确匹配: 高权重
- 金额范围匹配: 直接匹配
    
  
## 测试策略

### 测试分层
1. **单元测试**: 纯粹的业务逻辑和规则匹配
2. **集成测试**: Repository、Service、Database交互
3. **UI测试**: 页面渲染和用户交互
4. **端到端测试**: 模拟用户完整使用流程

### 测试工具
- **JUnit 5**: 单元测试框架
- **Mockk**: Mock对象创建
- **Truth**: 断言库
- **Espresso**: UI自动化测试
- **Android Instrumented Tests**: 集成测试

### 关键测试点
1. 待确认交易转化正式交易的流程
2. 分类规则匹配正确性
3. 多级类别查询性能
4. 无障碍服务数据提取准确性
5. 数据库查询响应时间
6. 规则优先级执行正确性

## 范围界定

### 包含 (In Scope)
1. Android平台原生App开发
2. 本地数据存储和处理
3. 无障碍服务读取账单
4. 智能分类规则引擎
5. 多支付账户管理
6. 基础统计报表
7. 手动记账功能
8. 类别和规则管理

### 排除 (Out of Scope)
1. 云端同步和备份
2. 跨平台支持 (iOS/Web)
3. 购物车/计算器功能
4. 银行API集成
5. 财务顾问AI
6. 多人共享记账
7. 复杂预算系统设计
8. 报表导出PDF (初期)

## 进一步说明

### 未来扩展
1. 机器学习优化分类规则
2. 多维度预算控制
3. 仪表盘可视化
4. 定期财务总结
5. 更多支付账户类型
6. 自定义报表导出

### 风险点
1. 无障碍服务稳定性
2. 提取准确率优化
3. 用户体验流畅度
4. 性能优化
5. 数据安全问题

### 关键成功因素
1. 自动捕获的准确性
2. 分类规则的智能化
3. 支付账户管理的便捷性
4. 整体用户体验
5. 软件的可靠性

## 附录

### 默认类别示例

**一级支出类别**:
1. 餐饮 (早餐/午餐/晚餐/夜宵/零食/饮料奶茶/粮油副食)
2. 购物 (网购/超市/蔬菜瓜果/服饰鞋帽/日用百货/美妆个护/数码家电/配饰包袋)
3. 娱乐 (电影演出/游戏/KTV/团建聚会/棋牌桌游/旅游度假/会员订阅)
4. 居家 (房租房贷/家居大件/厨房用品/水电燃气/宽带话费/车位/物业维修/保洁/快递)
5. 出行 (公交地铁/出租车/高铁/飞机/加油/充电/停车/高速费/修车保养)
6. 宠物 (宠物食品/宠物用品/宠物医疗/宠物洗护)
7. 学习提升 (课程/学习培训/健身)
8. 人情社交 (红包/礼物/请客)
9. 健康 (医院/买药/保健品)
10. 其它 (固定兜底分类)

### 默认支付账户示例
1. 花呗
2. 支付宝余额
3. 微信支付
4. 云闪付
5. 招行储蓄卡
6. 工行信用卡
7. 现金
8. 备用金

---

*此技术规格书基于当前对话和领域模型制定，将根据项目进展在需要时更新。*