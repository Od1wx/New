package com.hayat.subscribermanager

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hayat.subscribermanager.data.AppDatabase
import com.hayat.subscribermanager.data.Subscriber
import com.hayat.subscribermanager.data.SubscriberRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StatusFilter { ALL, ACTIVE, EXPIRED, ONLINE, OFFLINE }

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SubscriberViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: SubscriberRepository

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _statusFilter = MutableStateFlow(StatusFilter.ALL)
    val statusFilter: StateFlow<StatusFilter> = _statusFilter

    val subscribers: StateFlow<List<Subscriber>>

    init {
        val dao = AppDatabase.getInstance(application).subscriberDao()
        repository = SubscriberRepository(dao)

        val rawList = _searchQuery.flatMapLatest { query -> repository.search(query) }

        subscribers = combine(rawList, _statusFilter) { list, filter ->
            when (filter) {
                StatusFilter.ALL -> list
                StatusFilter.ACTIVE -> list.filter { it.isActive }
                StatusFilter.EXPIRED -> list.filter { !it.isActive }
                StatusFilter.ONLINE -> list.filter { it.isOnline }
                StatusFilter.OFFLINE -> list.filter { !it.isOnline }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(filter: StatusFilter) {
        _statusFilter.value = filter
    }

    fun saveSubscriber(subscriber: Subscriber) {
        viewModelScope.launch {
            if (subscriber.id == 0L) {
                repository.save(subscriber)
            } else {
                repository.update(subscriber)
            }
        }
    }

    fun deleteSubscriber(subscriber: Subscriber) {
        viewModelScope.launch { repository.delete(subscriber) }
    }

    fun toggleOnline(subscriber: Subscriber) {
        viewModelScope.launch {
            repository.update(subscriber.copy(isOnline = !subscriber.isOnline))
        }
    }

    fun toggleActive(subscriber: Subscriber) {
        viewModelScope.launch {
            repository.update(subscriber.copy(isActive = !subscriber.isActive))
        }
    }

    suspend fun getById(id: Long): Subscriber? = repository.getById(id)
}
