package com.mavbank.feature.officer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.IdentityStatus
import com.mavbank.domain.officer.*
import kotlinx.coroutines.launch
import java.util.UUID

private fun <T> AppResult<T>.display(success: (T) -> String): String = when (this) {
    is AppResult.Success -> success(value)
    is AppResult.Failure -> when (val reason = error) {
        com.mavbank.core.common.AppError.Unauthorized -> "Không đủ quyền hoặc CCCD/eKYC chưa hợp lệ"
        com.mavbank.core.common.AppError.Unavailable -> "Chức năng chưa khả dụng ở môi trường này"
        is com.mavbank.core.common.AppError.Unknown -> reason.message
    }
}

@Composable
private fun OfficerPage(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (onBack != null) TextButton(onClick = onBack) { Text("← Quay lại") }
        Text(title, style = MaterialTheme.typography.headlineMedium)
        content()
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
}

@Composable
fun OfficerDashboard(name: String, navigate: (String) -> Unit, logout: () -> Unit) = OfficerPage("MAV Bank · Cán bộ") {
    Text("Xin chào, $name")
    listOf(
        "Tạo khách hàng" to "onboarding", "Tra cứu / chỉnh sửa khách hàng" to "customers",
        "Mở tài khoản" to "account", "Tạo khoản vay thế chấp" to "mortgage",
        "Điều chỉnh lãi suất tiết kiệm" to "rates", "Giao dịch tại quầy" to "counter",
        "Hỗ trợ sinh trắc học" to "biometrics", "Hồ sơ cán bộ" to "profile"
    ).forEach { (label, route) -> ElevatedCard(Modifier.fillMaxWidth().clickable { navigate(route) }) {
        Text(label, Modifier.padding(20.dp), style = MaterialTheme.typography.titleMedium)
    } }
    TextButton(onClick = logout) { Text("Đăng xuất") }
}

@Composable
fun OfficerProfile(name: String, id: UserId, onBack: () -> Unit, logout: () -> Unit) = OfficerPage("Hồ sơ cán bộ", onBack) {
    Text("Họ tên: $name")
    Text("Mã cán bộ: ${id.value}")
    Text("Vai trò: Cán bộ ngân hàng")
    TextButton(onClick = logout) { Text("Đăng xuất") }
}

@Composable
fun OfficerOnboarding(operations: OfficerOperations, onBack: () -> Unit, onBiometrics: (UserId) -> Unit) {
    val scope = rememberCoroutineScope()
    var stage by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }; var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }; var address by remember { mutableStateOf("") }
    var cccd by remember { mutableStateOf("") }; var customerId by remember { mutableStateOf<UserId?>(null) }
    var message by remember { mutableStateOf("") }
    OfficerPage(if (stage == 0) "Tạo khách hàng · Thông tin" else "CCCD / eKYC", onBack) {
        if (stage == 0) {
            Field(name, { name = it }, "Họ tên")
            Field(phone, { phone = it }, "Số điện thoại")
            Field(email, { email = it }, "Email")
            Field(address, { address = it }, "Địa chỉ")
            Field(cccd, { cccd = it }, "Số CCCD")
            Button(onClick = { scope.launch {
                val result = operations.createCustomer(OfficerCustomer(UserId(""), name, phone, email, address, cccd, IdentityStatus.NOT_VERIFIED))
                message = result.display { "Đã tạo khách hàng ${it.value}" }
                if (result is AppResult.Success) { customerId = result.value; stage = 1 }
            } }) { Text("Tiếp tục CCCD / eKYC") }
        } else {
            Text("Khách hàng: ${customerId?.value}")
            Text("Kiểm tra CCCD và kết quả eKYC trước khi xác nhận. Ảnh CCCD không được lưu trong hồ sơ này.")
            Button(onClick = { customerId?.let { id -> scope.launch {
                message = operations.updateIdentity(id, IdentityStatus.VERIFIED).display { "CCCD/eKYC đã xác minh" }
            } } }) { Text("Xác nhận eKYC hợp lệ") }
            OutlinedButton(onClick = { customerId?.let(onBiometrics) }) { Text("Tùy chọn: hỗ trợ sinh trắc") }
            TextButton(onClick = onBack) { Text("Hoàn tất, để sinh trắc sau") }
        }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun OfficerCustomers(operations: OfficerOperations, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }; var rows by remember { mutableStateOf<List<OfficerCustomer>>(emptyList()) }
    var selected by remember { mutableStateOf<OfficerCustomer?>(null) }; var message by remember { mutableStateOf("") }
    var name by remember(selected) { mutableStateOf(selected?.fullName.orEmpty()) }
    var phone by remember(selected) { mutableStateOf(selected?.phone.orEmpty()) }
    var email by remember(selected) { mutableStateOf(selected?.email.orEmpty()) }
    var address by remember(selected) { mutableStateOf(selected?.address.orEmpty()) }
    OfficerPage("Tra cứu khách hàng", onBack) {
        Field(query, { query = it }, "Tên / mã khách hàng / CCCD")
        Button(onClick = { scope.launch { message = operations.findCustomers(query).display { rows = it; "${it.size} khách hàng" } } }) { Text("Tra cứu") }
        rows.forEach { row -> ElevatedCard(Modifier.fillMaxWidth().clickable { selected = row }) {
            Column(Modifier.padding(16.dp)) { Text(row.fullName); Text("${row.id.value} · ${row.identityStatus}") }
        } }
        selected?.let { customer ->
            HorizontalDivider(); Text("Chỉnh sửa ${customer.id.value}", style = MaterialTheme.typography.titleMedium)
            Text("CCCD/eKYC: ${customer.identityStatus}")
            Field(name, { name = it }, "Họ tên"); Field(phone, { phone = it }, "Điện thoại")
            Field(email, { email = it }, "Email"); Field(address, { address = it }, "Địa chỉ")
            Button(onClick = { scope.launch {
                message = operations.updateCustomer(customer.copy(fullName = name, phone = phone, email = email, address = address)).display { "Đã cập nhật" }
            } }) { Text("Lưu chỉnh sửa") }
        }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun OfficerAccountOpening(operations: OfficerOperations, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); var id by remember { mutableStateOf("") }
    var product by remember { mutableStateOf(AccountProduct.CHECKING) }
    var amount by remember { mutableStateOf("") }; var term by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    OfficerPage("Mở tài khoản", onBack) {
        Text("Yêu cầu CCCD/eKYC hợp lệ. Không yêu cầu đăng ký khuôn mặt.")
        Field(id, { id = it }, "Mã khách hàng")
        Row { RadioButton(product == AccountProduct.CHECKING, { product = AccountProduct.CHECKING }); Text("Thanh toán", Modifier.padding(top = 12.dp))
            RadioButton(product == AccountProduct.SAVINGS, { product = AccountProduct.SAVINGS }); Text("Tiết kiệm", Modifier.padding(top = 12.dp)) }
        if (product == AccountProduct.SAVINGS) { Field(amount, { amount = it }, "Số tiền (VND)"); Field(term, { term = it }, "Kỳ hạn (tháng)") }
        Button(onClick = { scope.launch { message = operations.openAccount(UserId(id.trim()), product,
            if (product == AccountProduct.SAVINGS) amount.toLongOrNull() ?: -1 else 0,
            if (product == AccountProduct.SAVINGS) term.toIntOrNull() else null).display { "Đã mở: $it" } } }) { Text("Mở tài khoản") }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun OfficerMortgage(operations: OfficerOperations, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); var id by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }; var term by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }; var collateral by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    OfficerPage("Tạo khoản vay thế chấp", onBack) {
        Field(id, { id = it }, "Mã khách hàng"); Field(amount, { amount = it }, "Số tiền vay (VND)")
        Field(term, { term = it }, "Kỳ hạn (tháng)"); Field(rate, { rate = it }, "Lãi suất năm (%)")
        Field(collateral, { collateral = it }, "Tài sản bảo đảm")
        Button(onClick = { scope.launch { message = operations.createMortgage(MortgageDraft(UserId(id.trim()),
            amount.toLongOrNull() ?: -1, term.toIntOrNull() ?: -1, rate.toDoubleOrNull() ?: -1.0, collateral)).display { "Đã tạo khoản vay: $it" } } }) { Text("Tạo khoản vay") }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun OfficerInterestRates(operations: OfficerOperations, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); var rates by remember { mutableStateOf<List<SavingRate>>(emptyList()) }
    var term by remember { mutableStateOf("") }; var rate by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { message = operations.getSavingRates().display { rates = it; "" } }
    OfficerPage("Lãi suất tiết kiệm", onBack) {
        rates.forEach { Text("${it.termMonths} tháng · ${it.annualPercent}% / năm") }
        Field(term, { term = it }, "Kỳ hạn (tháng)"); Field(rate, { rate = it }, "Lãi suất mới (% / năm)")
        Button(onClick = { scope.launch {
            message = operations.updateSavingRate(SavingRate(term.toIntOrNull() ?: -1, rate.toDoubleOrNull() ?: -1.0)).display { "Đã cập nhật" }
            val refreshed = operations.getSavingRates(); if (refreshed is AppResult.Success) rates = refreshed.value
        } }) { Text("Lưu lãi suất") }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun OfficerCounter(operations: OfficerOperations, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); var id by remember { mutableStateOf("") }
    var account by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    var deposit by remember { mutableStateOf(true) }; var message by remember { mutableStateOf("") }
    var key by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var busy by remember { mutableStateOf(false) }
    OfficerPage("Giao dịch tại quầy", onBack) {
        Field(id, { id = it; key = UUID.randomUUID().toString() }, "Mã khách hàng")
        Field(account, { account = it; key = UUID.randomUUID().toString() }, "Mã tài khoản thanh toán")
        Field(amount, { amount = it; key = UUID.randomUUID().toString() }, "Số tiền (VND)")
        Row { RadioButton(deposit, { deposit = true; key = UUID.randomUUID().toString() }); Text("Nộp", Modifier.padding(top = 12.dp))
            RadioButton(!deposit, { deposit = false; key = UUID.randomUUID().toString() }); Text("Rút", Modifier.padding(top = 12.dp)) }
        Button(enabled = !busy, onClick = { busy = true; scope.launch {
            message = operations.counterTransaction(UserId(id.trim()), account.trim(),
                amount.toLongOrNull() ?: -1, deposit, key).display { "Mã giao dịch: $it" }
            busy = false
        } }) { Text("Xác nhận giao dịch") }
        if (message.isNotBlank()) Text(message)
    }
}

@Composable
fun OfficerBiometrics(operations: OfficerBiometricOperations, initialCustomer: UserId?, demo: Boolean,
    onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var id by remember(initialCustomer) { mutableStateOf(initialCustomer?.value.orEmpty()) }
    var status by remember { mutableStateOf("") }; var message by remember { mutableStateOf("") }
    OfficerPage("Hỗ trợ sinh trắc học", onBack) {
        Field(id, { id = it }, "Mã khách hàng")
        Text("Chỉ hiển thị trạng thái đăng ký. Không hiển thị ảnh hoặc dữ liệu khuôn mặt.")
        Button(onClick = { scope.launch { message = operations.status(UserId(id.trim())).display { status = it.status.name; "" } } }) { Text("Xem trạng thái") }
        Text("Trạng thái: ${status.ifBlank { "Chưa tra cứu" }}")
        Button(onClick = { scope.launch { message = operations.request(UserId(id.trim())).display { "Đã mở quyền và gửi yêu cầu" } } }) { Text("Mở quyền / gửi yêu cầu tự đăng ký") }
        if (demo) Button(onClick = { scope.launch { message = operations.counterScan(UserId(id.trim()), "demo-counter-proof").display { "Quét tại quầy hoàn tất" } } }) { Text("Mô phỏng quét tại quầy") }
        if (message.isNotBlank()) Text(message)
    }
}
