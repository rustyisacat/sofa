package com.rusty.sofa.timer

import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.first

/** Narrow seam so [TimerManager] can be unit-tested without a real Android Context/DataStore. */
interface TimerPersistence {
    suspend fun load(): TimerState
    suspend fun save(state: TimerState)
}

class DataStoreTimerPersistence(private val store: SofaDataStore) : TimerPersistence {
    override suspend fun load(): TimerState =
        store.flowOf(SofaDataStore.KEY_TIMER_STATE, TimerState.serializer(), TimerState()).first()

    override suspend fun save(state: TimerState) {
        store.save(SofaDataStore.KEY_TIMER_STATE, TimerState.serializer(), state)
    }
}

class InMemoryTimerPersistence(initial: TimerState = TimerState()) : TimerPersistence {
    private var current = initial
    override suspend fun load(): TimerState = current
    override suspend fun save(state: TimerState) {
        current = state
    }
}
