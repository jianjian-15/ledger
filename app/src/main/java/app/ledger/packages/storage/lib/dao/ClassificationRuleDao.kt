package app.ledger.packages.storage.lib.dao

import androidx.room.*
import app.ledger.packages.model.ClassificationRule

/**
 * 分类规则DAO - 管理分类规则的持久化操作
 */
@Dao
interface ClassificationRuleDao {
    
    @Query("SELECT * FROM classification_rules WHERE enabled = 1 ORDER BY priority ASC, created_at ASC, id ASC")
    suspend fun getEnabledRules(): List<ClassificationRule>
    
    @Query("SELECT * FROM classification_rules WHERE id = :id")
    suspend fun getRuleById(id: String): ClassificationRule?
    
    @Query("SELECT * FROM classification_rules ORDER BY priority ASC, created_at ASC, id ASC")
    suspend fun getAllRules(): List<ClassificationRule>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: ClassificationRule): Long
    
    @Update
    suspend fun update(rule: ClassificationRule)
    
    @Delete
    suspend fun delete(rule: ClassificationRule)
    
    @Query("DELETE FROM classification_rules WHERE id = :id")
    suspend fun deleteById(id: String)
    
    @Query("UPDATE classification_rules SET match_count = match_count + 1 WHERE id = :id")
    suspend fun incrementMatchCount(id: String)
    
    @Query("UPDATE classification_rules SET accuracy = accuracy * 0.9 + :accuracy * 0.1 WHERE id = :id")
    suspend fun updateAccuracy(id: String, accuracy: Float)
    
    @Query("UPDATE classification_rules SET enabled = 0")
    suspend fun disableAllRules()
    
    @Query("UPDATE classification_rules SET enabled = 1")
    suspend fun enableAllRules()
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vararg rules: ClassificationRule)
    
    @Query("DELETE FROM classification_rules")
    suspend fun deleteAll()
}