package com.example.bajeti.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.example.bajeti.data.ApiClient
import com.example.bajeti.data.GroupSummary
import com.example.bajeti.ui.theme.SurfaceWhite
import com.example.bajeti.ui.theme.TealPrimary
import com.example.bajeti.ui.theme.TealSurface
import com.example.bajeti.ui.theme.TextPrimary

@Composable
internal fun GroupScopeTopBar(
    onNavigateToMore: () -> Unit = {},
    onNavigateToGroups: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onScopeChanged: () -> Unit = {},
) {
    val selectedGroupId by ApiClient.selectedGroupIdFlow.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    var groups by remember { mutableStateOf<List<GroupSummary>>(emptyList()) }

    suspend fun loadGroups() {
        val token = when (val result = Clerk.auth.getToken()) {
            is ClerkResult.Success -> result.value
            else -> null
        } ?: return
        groups = ApiClient.summaryApi.getGroups("Bearer $token").groups
        if (selectedGroupId != null && groups.none { it.id == selectedGroupId }) {
            ApiClient.setSelectedGroupId(null)
        }
    }

    LaunchedEffect(Unit) {
        loadGroups()
    }

    val selectedGroup = groups.find { it.id == selectedGroupId }
    val title = selectedGroup?.name ?: "Personal Bajeti"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceWhite)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .clickable { expanded = true }
                    .background(TealSurface, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.ExpandMore, contentDescription = "Change group", tint = TealPrimary)
            }

            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("Personal Bajeti") },
                    leadingIcon = {
                        if (selectedGroupId == null) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = TealPrimary)
                        }
                    },
                    onClick = {
                        expanded = false
                        ApiClient.setSelectedGroupId(null)
                        onScopeChanged()
                    },
                )
                groups.forEach { group ->
                    DropdownMenuItem(
                        text = { Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = {
                            if (selectedGroupId == group.id) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = TealPrimary)
                            }
                        },
                        onClick = {
                            expanded = false
                            ApiClient.setSelectedGroupId(group.id)
                            onScopeChanged()
                        },
                    )
                }
                DropdownMenuItem(
                    text = { Text("New group") },
                    leadingIcon = {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = TealPrimary)
                    },
                    onClick = {
                        expanded = false
                        onNavigateToGroups()
                    },
                )
            }
        }

        Spacer(Modifier.width(10.dp))
        IconButton(onClick = onRefresh, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = TealPrimary)
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(TealPrimary, CircleShape)
                .clickable(onClick = onNavigateToMore),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Person, contentDescription = "More", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}
