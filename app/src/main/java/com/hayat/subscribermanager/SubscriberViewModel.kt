package com.hayat.subscribermanager

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hayat.subscribermanager.data.AppDatabase
import com.hayat.subscribermanager.data.Subscriber
import com.hayat.subscribermanager.data.SubscriberRepository
import com.hayat.subscribermanager.sas.SasClient
import com.hayat.subscribermanager.sas.describeCertificates
import com.hayat.subscribermanager.sas.readServerCertificates
import java.net.URL
import javax.net.ssl.SSLException
import com.hayat.subscribermanager.sas.parseExpiry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    private val client = SasClient()
    private val syncLock = Mutex()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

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
                StatusFilter.ACTIVE -> list.filter { it.activeNow() == true }
                StatusFilter.EXPIRED -> list.filter { it.activeNow() == false }
                StatusFilter.ONLINE -> list.filter { it.onlineNow() == true }
                StatusFilter.OFFLINE -> list.filter { it.onlineNow() == false }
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
            val id = if (subscriber.id == 0L) {
                repository.save(subscriber)
            } else {
                repository.update(subscriber)
                subscriber.id
            }
            syncLock.withLock { sync(id) }
        }
    }

    fun deleteSubscriber(subscriber: Subscriber) {
        viewModelScope.launch { repository.delete(subscriber) }
    }

    fun refresh(subscriber: Subscriber) {
        viewModelScope.launch { syncLock.withLock { sync(subscriber.id) } }
    }

    fun refreshAll() {
        if (_syncing.value) return
        _syncing.value = true
        _message.value = null
        viewModelScope.launch {
            try {
                var failures = 0
                for (subscriber in repository.observeAll().first()) {
                    val ok = syncLock.withLock { sync(subscriber.id) }
                    failures = if (ok) 0 else failures + 1
                    // نتوقف حتى ما تنحظر من السيرفر بسبب محاولات فاشلة متتالية
                    if (failures >= 3) {
                        _message.value = "توقف التحديث بعد 3 محاولات فاشلة متتالية"
                        break
                    }
                }
            } finally {
                _syncing.value = false
            }
        }
    }

    suspend fun diagnose(username: String, password: String): String = withContext(Dispatchers.IO) {
        try {
            client.diagnose(username, password)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SSLException) {
            val certificates = runCatching {
                describeCertificates(readServerCertificates(URL(SasClient.DEFAULT_BASE_URL).host))
            }.getOrElse { "ما قدرنا نقرأ الشهادة: ${it.message}" }
            "خطأ: ${e.message}\n\n$certificates"
        } catch (e: Exception) {
            "خطأ: ${e.javaClass.simpleName}: ${e.message}"
        }
    }

    private suspend fun sync(id: Long): Boolean {
        val target = repository.getById(id) ?: return true
        val result = try {
            Result.success(withContext(Dispatchers.IO) { client.fetchStatus(target.username, target.password) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        // نقرأ من جديد حتى ما نمسح تعديل صار أثناء الانتظار
        val current = repository.getById(id) ?: return true
        if (current.username != target.username || current.password != target.password) return true
        val status = result.getOrNull()
        repository.update(
            if (status != null) {
                val expiry = status.expiration ?: current.expiryDate
                current.copy(
                    name = current.name.ifBlank { status.fullName.orEmpty() },
                    expiryDate = expiry,
                    isActive = parseExpiry(expiry)?.after(Date()) ?: false,
                    isOnline = status.isOnline ?: false,
                    onlineKnown = status.isOnline != null,
                    lastSync = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()),
                    syncError = null
                )
            } else {
                val error = result.exceptionOrNull()
                current.copy(
                    onlineKnown = false,
                    syncError = if (error is SSLException) {
                        "الموبايل ما يثق بشهادة الموقع. افتح المشترك واضغط «تشخيص الاتصال»"
                    } else {
                        error?.message ?: error?.javaClass?.simpleName
                    }
                )
            }
        )
        return status != null
    }

    suspend fun getById(id: Long): Subscriber? = repository.getById(id)
}
