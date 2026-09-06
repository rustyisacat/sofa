package com.rusty.sofa.automation

import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class AutomationRepository(private val store: SofaDataStore) {

    val rules: Flow<List<AutomationRule>> =
        store.listFlowOf(SofaDataStore.KEY_AUTOMATION_RULES, AutomationRule.serializer())

    suspend fun upsert(rule: AutomationRule) {
        val list = rules.first().filterNot { it.id == rule.id } + rule
        store.saveList(SofaDataStore.KEY_AUTOMATION_RULES, AutomationRule.serializer(), list)
    }

    suspend fun delete(id: String) {
        val list = rules.first().filterNot { it.id == id }
        store.saveList(SofaDataStore.KEY_AUTOMATION_RULES, AutomationRule.serializer(), list)
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        val list = rules.first().map { if (it.id == id) it.copy(enabled = enabled) else it }
        store.saveList(SofaDataStore.KEY_AUTOMATION_RULES, AutomationRule.serializer(), list)
    }
}
