package com.mavbank.feature.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mavbank.domain.banking.CheckingAccount
import com.mavbank.core.model.UserId

/** Manual entry remains visible even while recipient verification is unavailable. */
@Composable
fun TransferForm(customerId: UserId, checking: List<CheckingAccount>) {
    val owned = checking.filter { it.ownerId == customerId }
    var sourceId by remember { mutableStateOf<String?>(null) }
    var bank by remember { mutableStateOf("MAV") }
    var recipient by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var review by remember { mutableStateOf(false) }
    val source = owned.firstOrNull { it.id == sourceId }
    val units = amount.toLongOrNull()
    val valid = source != null && recipient.matches(Regex("[0-9]{6,20}")) &&
        units != null && units > 0 && units <= source.balance.minorUnits / 100
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Chuyển tiền", style = MaterialTheme.typography.headlineSmall)
        if (review) {
            Text("Kiểm tra thông tin giao dịch", style = MaterialTheme.typography.titleMedium)
            Text("Tài khoản nguồn: " + source?.number)
            Text("Ngân hàng nhận: " + bank)
            Text("Số tài khoản nhận: " + recipient)
            Text("Số tiền: " + amount + " ₫")
            Text("Chưa thể xác minh tên người nhận. Vui lòng thử lại khi dịch vụ tra cứu sẵn sàng.")
            OutlinedButton(onClick = { review = false }) { Text("Chỉnh sửa") }
            return@Column
        }
        Text("Tài khoản nguồn", style = MaterialTheme.typography.titleMedium)
        owned.forEach { account ->
            OutlinedButton(onClick = { sourceId = account.id }, modifier = Modifier.fillMaxWidth()) {
                Text((if (sourceId == account.id) "✓  " else "") + account.number + " · " + account.balance.display())
            }
        }
        Text("Ngân hàng nhận", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("MAV", "VCB", "CTG", "BIDV").forEach { code ->
                TextButton(onClick = { bank = code }) {
                    Text(code, color = if (bank == code) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("TCB", "MB", "AGB").forEach { code ->
                TextButton(onClick = { bank = code }) {
                    Text(code, color = if (bank == code) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        OutlinedTextField(recipient, { recipient = it.filter(Char::isDigit).take(20) },
            label = { Text("Số tài khoản người nhận") }, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(15) },
            label = { Text("Số tiền (VND)") }, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Button(onClick = { review = true }, enabled = valid) { Text("Kiểm tra thông tin") }
    }
}
