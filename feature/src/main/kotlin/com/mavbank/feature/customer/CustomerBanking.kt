package com.mavbank.feature.customer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.*
import com.mavbank.domain.security.SecurityGateway
import com.mavbank.domain.security.TransactionAuthPolicy
import com.mavbank.feature.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ink = Color(0xFF1A0833)
private val muted = Color(0xFF8A8CA3)
private val deep = Color(0xFF3D0CA6)
private val vi = Locale.forLanguageTag("vi-VN")
internal fun Money.display() = NumberFormat.getIntegerInstance(vi).format(minorUnits / 100) + " ₫"
private enum class Page { HOME, ACCOUNTS, CHECKING, SAVINGS, WITHDRAW_SAVINGS, LOAN, HISTORY, TRANSFER, RECEIVE, UTILITIES, BRANCHES, CHATBOT }
private enum class Tab { CHECKING, SAVINGS, LOANS }

@Composable
fun CustomerBanking(customerId: UserId, banking: BankingRepository, users: UserRepository,
                    commands: MoneyCommandGateway, catalog: UtilityCatalog, security: SecurityGateway, policy: TransactionAuthPolicy, newDevice: Boolean,
                    branches: com.mavbank.domain.branches.BranchGateway,
                    onSecurity: () -> Unit, onLogout: () -> Unit) {
    val checking by remember(customerId, banking) { banking.observeChecking(customerId) }.collectAsState(emptyList())
    val savings by remember(customerId, banking) { banking.observeSavings(customerId) }.collectAsState(emptyList())
    val loans by remember(customerId, banking) { banking.observeLoans(customerId) }.collectAsState(emptyList())
    val transactions by remember(customerId, banking) { banking.observeTransactions(customerId) }.collectAsState(emptyList())
    var name by remember(customerId) { mutableStateOf("") }
    var page by remember(customerId) { mutableStateOf(Page.HOME) }
    var tab by remember { mutableStateOf(Tab.CHECKING) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(customerId, users) { name = (users.getUser(customerId) as? AppResult.Success)?.value?.fullName.orEmpty() }
    Column(Modifier.fillMaxSize().background(Color(0xFFF0F1F7))) {
        Box(Modifier.weight(1f)) {
            when (page) {
                Page.HOME -> Home(name, checking.firstOrNull(),
                    onAccounts = { page = Page.ACCOUNTS }, onTransfer = { page = Page.TRANSFER },
                    onReceive = { page = Page.RECEIVE }, onHistory = { page = Page.HISTORY },
                    onUtilities = { page = Page.UTILITIES }, onBranches = { page = Page.BRANCHES })
                Page.ACCOUNTS -> Content("Tài khoản") {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Tab.entries.forEach { item ->
                            TextButton(onClick = { tab = item }) {
                                Text(when (item) { Tab.CHECKING -> "Thanh toán"; Tab.SAVINGS -> "Tiết kiệm"; Tab.LOANS -> "Tiền vay" },
                                    color = if (tab == item) deep else muted)
                            }
                        }
                    }
                    when (tab) {
                        Tab.CHECKING -> {
                            if (checking.isEmpty()) Text("Chưa có tài khoản thanh toán")
                            checking.forEach { a -> CardRow("Tài khoản thanh toán", a.number, a.balance.display()) { selectedId = a.id; page = Page.CHECKING } }
                        }
                        Tab.SAVINGS -> {
                            if (savings.isEmpty()) Text("Chưa có sổ tiết kiệm")
                            savings.forEach { a -> CardRow("Sổ tiết kiệm", a.id, a.principal.display()) { selectedId = a.id; page = Page.SAVINGS } }
                        }
                        Tab.LOANS -> {
                            if (loans.isEmpty()) Text("Chưa có khoản vay")
                            loans.forEach { a -> CardRow("Khoản vay thế chấp", a.id, a.outstanding.display()) { selectedId = a.id; page = Page.LOAN } }
                        }
                    }
                }
                Page.CHECKING -> Content("Chi tiết tài khoản") {
                    checking.find { it.id == selectedId }?.let { a ->
                        CardRow("Tài khoản thanh toán", a.number, a.balance.display())
                        Info("Số tài khoản", a.number)
                        Info("Số dư khả dụng", a.balance.display())
                        TextButton(onClick = { page = Page.HISTORY }) { Text("Xem lịch sử giao dịch") }
                        TextButton(onClick = { page = Page.RECEIVE }) { Text("Nhận tiền") }
                    } ?: Text("Tài khoản không còn khả dụng")
                }
                Page.SAVINGS -> Content("Chi tiết sổ tiết kiệm") {
                    savings.find { it.id == selectedId }?.let { a ->
                        CardRow("Sổ tiết kiệm", a.id, a.principal.display())
                        Info("Trạng thái", a.status)
                        Info("Số dư gốc", a.principal.display())
                        Button(onClick = { page = Page.WITHDRAW_SAVINGS }) { Text("Rút về tài khoản thanh toán") }
                    } ?: Text("Sổ tiết kiệm không còn khả dụng")
                }
                Page.WITHDRAW_SAVINGS -> SavingsWithdrawal(customerId, selectedId, savings, checking,
                    commands, security, policy, newDevice, onDone = { page = Page.ACCOUNTS })
                Page.LOAN -> Content("Chi tiết khoản vay") {
                    loans.find { it.id == selectedId }?.let { a ->
                        CardRow("Khoản vay thế chấp", a.id, a.outstanding.display())
                        Info("Trạng thái", a.status)
                        Info("Dư nợ", a.outstanding.display())
                        Text("Lịch trả nợ chưa có trong dữ liệu khoản vay hiện tại.")
                    } ?: Text("Khoản vay không còn khả dụng")
                }
                Page.HISTORY -> Content("Lịch sử giao dịch") {
                    if (transactions.isEmpty()) Text("Chưa có giao dịch")
                    transactions.sortedByDescending { it.createdAtMillis }.forEach { a ->
                        CardRow(a.type.name.replace('_', ' '),
                            SimpleDateFormat("dd/MM/yyyy HH:mm", vi).format(Date(a.createdAtMillis)),
                            a.amount.display() + " · " + a.status.name)
                    }
                }
                Page.TRANSFER -> TransferForm(customerId, checking)
                Page.RECEIVE -> Content("Nhận tiền") {
                    checking.forEach { a -> CardRow("MAV Bank · " + name, a.number, "Số tài khoản nhận") }
                    if (checking.isEmpty()) Text("Chưa có tài khoản nhận tiền")
                }
                Page.UTILITIES -> Utilities(customerId, checking, catalog, commands, security, policy, newDevice,
                    onBranches = { page = Page.BRANCHES }, onChatbot = { page = Page.CHATBOT })
                Page.BRANCHES -> com.mavbank.feature.customer.branches.BranchesScreen(branches) { page = Page.UTILITIES }
                Page.CHATBOT -> com.mavbank.feature.customer.chatbot.ChatbotScreen(
                    onNavigate = { destination -> page = when (destination) {
                        com.mavbank.domain.chatbot.CustomerDestination.UTILITIES -> Page.UTILITIES
                        com.mavbank.domain.chatbot.CustomerDestination.BRANCHES -> Page.BRANCHES
                        com.mavbank.domain.chatbot.CustomerDestination.ACCOUNTS -> Page.ACCOUNTS
                        com.mavbank.domain.chatbot.CustomerDestination.HISTORY -> Page.HISTORY
                    } }, onBack = { page = Page.UTILITIES })
            }
        }
        Row(Modifier.fillMaxWidth().background(deep, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).padding(12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            Nav("Trang chủ", { page = Page.HOME })
            Nav("Tài khoản", { page = Page.ACCOUNTS })
            Nav("Lịch sử", { page = Page.HISTORY })
            Nav("Tiện ích", { page = Page.UTILITIES })
            Nav("Bảo mật", onSecurity)
            Nav("Thoát", onLogout)
        }
    }
}

@Composable private fun Home(name: String, primary: CheckingAccount?, onAccounts: () -> Unit,
                              onTransfer: () -> Unit, onReceive: () -> Unit, onHistory: () -> Unit,
                              onUtilities: () -> Unit, onBranches: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp)) {
        Box(Modifier.fillMaxWidth().height(412.dp)) {
            Image(painterResource(R.drawable.bg_customer_home_hero), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Chào bạn!", color = Color(0xFFB79BFF))
                    Text(name.uppercase(vi), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.clickable(onClick = onAccounts)) {
                        Text("Tài khoản thanh toán  ›", color = Color(0xFFB79BFF))
                        Text(primary?.number ?: "Chưa có tài khoản", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onReceive, modifier = Modifier.weight(1f)) { Text("Nhận tiền") }
                        Button(onClick = onTransfer, modifier = Modifier.weight(1f)) { Text("Chuyển tiền") }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tài khoản của bạn", fontWeight = FontWeight.SemiBold, color = ink)
            Text("Xem tất cả", color = deep, modifier = Modifier.clickable(onClick = onAccounts))
        }
        Spacer(Modifier.height(10.dp))
        CardRow("Thanh toán", primary?.number ?: "—", primary?.balance?.display() ?: "—", onAccounts)
        TextButton(onClick = onHistory) { Text("Lịch sử giao dịch  ›") }
        Text("Tiện ích", fontWeight = FontWeight.SemiBold, color = ink)
        CardRow("Điện · Nước · Điện thoại · Máy bay", "Vé phim · Khách sạn", "Đơn hàng", onUtilities)
        CardRow("Bản đồ", "Chi nhánh gần nhất", "Xem đường đi", onBranches)
    }
}

@Composable private fun Content(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ink)
        content()
    }
}
@Composable private fun CardRow(title: String, subtitle: String, value: String, onClick: (() -> Unit)? = null) {
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White,
        modifier = if (onClick == null) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = muted)
            Text(subtitle, fontWeight = FontWeight.SemiBold, color = ink)
            Text(value, style = MaterialTheme.typography.titleLarge, color = deep)
        }
    }
}
@Composable private fun Info(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = muted)
        Text(value, color = ink, fontWeight = FontWeight.SemiBold)
    }
}
@Composable private fun Nav(label: String, onClick: () -> Unit) {
    Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.clickable(onClick = onClick).padding(4.dp))
}
