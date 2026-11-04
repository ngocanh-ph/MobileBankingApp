package com.mavbank.feature.customer.branches

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mavbank.core.common.AppResult
import com.mavbank.domain.branches.Branch
import com.mavbank.domain.branches.BranchGateway
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun BranchesScreen(gateway: BranchGateway, onBack: () -> Unit) {
    var branches by remember { mutableStateOf<List<Branch>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun refresh() {
        when (val result = gateway.nearest()) {
            is AppResult.Success -> { branches = result.value; message = null }
            is AppResult.Failure -> message = "Không tải được danh sách chi nhánh"
        }
    }
    LaunchedEffect(gateway) {
        refresh()
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Chi nhánh gần nhất", style = MaterialTheme.typography.headlineSmall)
        Text("Cho phép vị trí để sắp xếp theo khoảng cách; bạn vẫn có thể xem chi nhánh khi chưa cấp quyền.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { if (gateway.requestLocationAccess() is AppResult.Failure) message = "Không thể xin quyền vị trí" }) { Text("Dùng vị trí của tôi") }
            TextButton(onClick = { scope.launch { refresh() } }) { Text("Làm mới") }
        }
        message?.let { Text(it) }
        if (branches.isEmpty() && message == null) Text("Chưa có chi nhánh để hiển thị")
        branches.forEach { branch ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(branch.name, style = MaterialTheme.typography.titleMedium)
                    Text(branch.address)
                    branch.distanceKm?.let { Text(String.format(Locale.forLanguageTag("vi-VN"), "%.1f km", it)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { if (gateway.openMap(branch) is AppResult.Failure) message = "Không mở được bản đồ" }) { Text("Bản đồ") }
                        TextButton(onClick = { if (gateway.openWalkingDirections(branch) is AppResult.Failure) message = "Không mở được chỉ đường" }) { Text("Đi bộ") }
                    }
                }
            }
        }
        TextButton(onClick = onBack) { Text("Về tiện ích") }
    }
}
