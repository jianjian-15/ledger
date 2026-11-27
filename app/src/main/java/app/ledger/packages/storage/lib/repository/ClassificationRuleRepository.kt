package app.ledger.packages.storage.lib.repository

import app.ledger.packages.storage.lib.dao.ClassificationRuleDao
import app.ledger.packages.model.ClassificationRule
import app.ledger.packages.contracts.ClassificationRuleRepository


class ClassificationRuleRepositoryImpl(private val classificationRuleDao: ClassificationRuleDao) : ClassificationRuleRepository {
    override suspend fun getAllRules(): List<ClassificationRule> = classificationRuleDao.getAllRules()
    
    override suspend fun getEnabledRules(): List<ClassificationRule> = classificationRuleDao.getEnabledRules()
    
    override suspend fun getRuleById(id: String): ClassificationRule? = classificationRuleDao.getRuleById(id)
    
    override suspend fun findMatchingRule(pattern: String): List<ClassificationRule> = 
        classificationRuleDao.getAllRules().filter {
            it.pattern.contains(pattern, ignoreCase = true) || it.description.contains(pattern, ignoreCase = true)
        }
    
    override suspend fun insert(rule: ClassificationRule): Long = classificationRuleDao.insert(rule)
    
    override suspend fun update(rule: ClassificationRule) = classificationRuleDao.update(rule)
    
    override suspend fun delete(rule: ClassificationRule) = classificationRuleDao.delete(rule)
    
    override suspend fun deleteById(id: String) = classificationRuleDao.deleteById(id)
    
    override suspend fun countRules(): Long = classificationRuleDao.getAllRules().size.toLong()
    
    override suspend fun disableAllRules() = classificationRuleDao.disableAllRules()
    
    override suspend fun enableAllRules() = classificationRuleDao.enableAllRules()
    
    override suspend fun insertAll(vararg rules: ClassificationRule) = classificationRuleDao.insertAll(*rules)
    
    override suspend fun deleteAll() = classificationRuleDao.deleteAll()
}