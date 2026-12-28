@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hayat.subscribermanager.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hayat.subscribermanager.StatusFilter
import com.hayat.subscribermanager.SubscriberViewModel
import com.hayat.subscribermanager.data.Subscriber

@Composable
fun SubscriberListScreen(
    viewModel: SubscriberViewModel,
    onAddClick: () -> Unit,
    onEditClick: (Long) -> Unit
) {
    val subscribers by viewModel.subscribers.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val filter by viewModel.statusFilter.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("إدارة المشتركين", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة مشترك")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setSearchQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("بحث بالاسم أو اسم المستخدم") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == StatusFilter.ALL,
                    onClick = { viewModel.setStatusFilter(StatusFilter.ALL) },
                    label = { Text("الكل") }
                )
                FilterChip(
                    selected = filter == StatusFilter.ACTIVE,
                    onClick = { viewModel.setStatusFilter(StatusFilter.ACTIVE) },
                    label = { Text("مفعل") }
                )
                FilterChip(
                    selected = filter == StatusFilter.EXPIRED,
                    onClick = { viewModel.setStatusFilter(StatusFilter.EXPIRED) },
                    label = { Text("منتهي") }
                )
                FilterChip(
                    selected = filter == StatusFilter.ONLINE,
                    onClick = { viewModel.setStatusFilter(StatusFilter.ONLINE) },
                    label = { Text("أونلاين") }
                )
                FilterChip(
                    selected = filter == StatusFilter.OFFLINE,
                    onClick = { viewModel.setStatusFilter(StatusFilter.OFFLINE) },
                    label = { Text("أوفلاين") }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (subscribers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "لا يوجد مشتركين. اضغط + لإضافة مشترك جديد.",
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(subscribers, key = { it.id }) { subscriber ->
                        SubscriberCard(
                            subscriber = subscriber,
                            onClick = { onEditClick(subscriber.id) },
                            onToggleOnline = { viewModel.toggleOnline(subscriber) },
                            onToggleActive = { viewModel.toggleActive(subscriber) },
                            onDelete = { viewModel.deleteSubscriber(subscriber) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriberCard(
    subscriber: Subscriber,
    onClick: () -> Unit,
    onToggleOnline: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(subscriber.name, fontWeight = FontWeight.Bold, fontSize = MaterialTheme.typography.titleMedium.fontSize)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleOnline) {
                        Icon(
                            Icons.Filled.Circle,
                            contentDescription = if (subscriber.isOnline) "أونلاين" else "أوفلاين",
                            tint = if (subscriber.isOnline) Color(0xFF2E7D32) else Color(0xFFBDBDBD),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text("اليوزر: ${subscriber.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)

            subscriber.expiryDate?.let {
                Text("تاريخ الانتهاء: $it", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(
                    text = if (subscriber.isActive) "مفعل" else "منتهي",
                    color = if (subscriber.isActive) Color(0xFF2E7D32) else Color(0xFFC62828),
                    onClick = onToggleActive
                )
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(
                    text = if (subscriber.isOnline) "أونلاين" else "أوفلاين",
                    color = if (subscriber.isOnline) Color(0xFF1565C0) else Color(0xFF757575),
                    onClick = onToggleOnline
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, color: Color, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.15f))
    ) {
        Text(
            text = text,
            color = color,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
