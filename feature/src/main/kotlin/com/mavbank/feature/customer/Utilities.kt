package com.mavbank.feature.customer

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.*
import com.mavbank.domain.security.*
import com.mavbank.feature.transactionauth.TransactionAuthFlow
import java.util.UUID
import kotlinx.coroutines.launch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.mavbank.feature.R

@Composable
fun Utilities(
    customerId: UserId, checking: List<CheckingAccount>, catalog: UtilityCatalog,
    commands: MoneyCommandGateway, security: SecurityGateway, policy: TransactionAuthPolicy,
    newDevice: Boolean, onBranches: () -> Unit, onChatbot: () -> Unit
) {
    var category by remember { mutableStateOf<UtilityCategory?>(null) }
    var reference by remember(category) { mutableStateOf("") }
    var optionA by remember(category) { mutableStateOf("") }
    var optionB by remember(category) { mutableStateOf("") }
    var optionC by remember(category) { mutableStateOf("") }
    var optionD by remember(category) { mutableStateOf("") }
    var roundTrip by remember(category) { mutableStateOf(false) }
    var sourceId by remember(category) { mutableStateOf<String?>(null) }
    var quote by remember(category) { mutableStateOf<UtilityQuote?>(null) }
    var challenge by remember(category) { mutableStateOf<AuthChallenge?>(null) }
    var message by remember(category) { mutableStateOf<String?>(null) }
    val coordinator = remember(category, policy, security) { TransactionAuthCoordinator(policy, security) }
    val source = checking.firstOrNull { it.id == sourceId && it.ownerId == customerId }
    val deviceId = remember { "android-session-" + UUID.randomUUID() }
    val prepare = remember(catalog) { PrepareUtilityPayment(catalog) }
    val submitPayment = remember(commands) { SubmitUtilityPayment(commands) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tiện ích", style = MaterialTheme.typography.headlineSmall)
        if (category == null) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFEFE8FF))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Hóa đơn sắp đến hạn", style = MaterialTheme.typography.titleMedium)
                    Text("Xem và thanh toán hóa đơn của bạn")
                    TextButton(onClick = { category = UtilityCategory.ELECTRICITY }) { Text("Thanh toán ngay  ›") }
                }
            }
            Text("Thanh toán", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    UtilityCategory.ELECTRICITY to Color(0xFFFFB020),
                    UtilityCategory.WATER to Color(0xFF3B6FF0),
                    UtilityCategory.MOBILE_TOPUP to Color(0xFF7C3AED),
                    UtilityCategory.ORDER to Color(0xFFFF6B4A)
                ).forEach { (item, tint) ->
                    Card(onClick = { category = item }, modifier = Modifier.weight(1f).height(96.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(shape = RoundedCornerShape(10.dp), color = tint.copy(alpha = 0.16f)) {
                                Text(when (item) {
                                    UtilityCategory.ELECTRICITY -> "⚡"; UtilityCategory.WATER -> "◉"
                                    UtilityCategory.MOBILE_TOPUP -> "▣"; else -> "▢"
                                }, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = tint)
                            }
                            Text(when (item) {
                                UtilityCategory.ELECTRICITY -> "Điện"; UtilityCategory.WATER -> "Nước"
                                UtilityCategory.MOBILE_TOPUP -> "Điện thoại"; else -> "Đơn hàng"
                            }, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            Text("Khám phá", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(UtilityCategory.MOVIE to R.drawable.img_util_movie, UtilityCategory.HOTEL to R.drawable.img_util_hotel).forEach { (item, art) ->
                    Card(onClick = { category = item }, modifier = Modifier.weight(1f).height(180.dp), shape = RoundedCornerShape(16.dp)) {
                        Box {
                            Image(painterResource(art), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Text(item.title, Modifier.padding(12.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Card(onClick = { category = UtilityCategory.FLIGHT }, modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F8FC))) {
                Text("Vé máy bay  ·  Một chiều / Khứ hồi  ›", Modifier.padding(18.dp))
            }
            Card(onClick = onBranches, modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEFE8FF))) {
                Text("Bản đồ  ·  Chi nhánh gần nhất  ›", Modifier.padding(18.dp))
            }
            TextButton(onClick = onChatbot) { Text("Trợ lý MAV  ›") }
            return@Column
        }
        val selected = category!!
        Text(selected.title, style = MaterialTheme.typography.titleLarge)
        if (challenge != null && quote != null && source != null) {
            val payable = quote!!
            TransactionAuthFlow(challenge!!, coordinator, challenge!!.revision,
                captureFace = { AppResult.Failure(AppError.Unavailable) },
                submit = { id ->
                    if (payable != quote || checking.none { it.id == source.id && it.ownerId == customerId })
                        AppResult.Failure(AppError.Unauthorized)
                    else when (val result = submitPayment.submit(MoneyCommand.UtilityPayment(
                        id, customerId, deviceId, source.id, payable.category, payable.reference, payable.amount))) {
                        is AppResult.Success -> AppResult.Success(Unit)
                        is AppResult.Failure -> result
                    }
                },
                onCancel = { challenge = null },
                onResult = { result ->
                    message = if (result is AppResult.Success) "Thanh toán thành công" else "Thanh toán thất bại hoặc chưa khả dụng"
                    challenge = null
                    if (result is AppResult.Success) quote = null
                })
            return@Column
        }
        if (quote == null) {
            when (selected) {
                UtilityCategory.ELECTRICITY, UtilityCategory.WATER, UtilityCategory.ORDER ->
                    OutlinedTextField(reference, { reference = it.take(80) }, label = { Text(selected.referenceLabel) }, modifier = Modifier.fillMaxWidth())
                UtilityCategory.MOBILE_TOPUP ->
                    OutlinedTextField(reference, { reference = it.filter(Char::isDigit).take(11) },
                        label = { Text("Số điện thoại") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                UtilityCategory.FLIGHT -> {
                    Row { listOf(false, true).forEach { trip ->
                        FilterChip(selected = roundTrip == trip, onClick = { roundTrip = trip },
                            label = { Text(if (trip) "Khứ hồi" else "Một chiều") })
                    } }
                    OutlinedTextField(optionA, { optionA = it.take(30) }, label = { Text("Điểm đi") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionB, { optionB = it.take(30) }, label = { Text("Điểm đến") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionC, { optionC = it.take(10) }, label = { Text("Ngày đi (dd/mm/yyyy)") }, modifier = Modifier.fillMaxWidth())
                    if (roundTrip) OutlinedTextField(optionD, { optionD = it.take(10) }, label = { Text("Ngày về (dd/mm/yyyy)") }, modifier = Modifier.fillMaxWidth())
                    Text("Giá vé và chỗ trống được xác nhận ở bước kiểm tra.")
                }
                UtilityCategory.MOVIE -> {
                    Text("Phim đang chiếu · Sắp chiếu")
                    OutlinedTextField(optionA, { optionA = it.take(40) }, label = { Text("Chọn phim") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionB, { optionB = it.take(40) }, label = { Text("Chọn rạp") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionC, { optionC = it.take(30) }, label = { Text("Chọn suất chiếu") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionD, { optionD = it.take(10) }, label = { Text("Chọn ghế") }, modifier = Modifier.fillMaxWidth())
                }
                UtilityCategory.HOTEL -> {
                    OutlinedTextField(optionA, { optionA = it.take(40) }, label = { Text("Điểm đến") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionB, { optionB = it.take(40) }, label = { Text("Khách sạn") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionC, { optionC = it.take(10) }, label = { Text("Nhận phòng (dd/mm/yyyy)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(optionD, { optionD = it.take(10) }, label = { Text("Trả phòng (dd/mm/yyyy)") }, modifier = Modifier.fillMaxWidth())
                }
            }
            val preparedReference = when (selected) {
                UtilityCategory.FLIGHT -> listOf(if (roundTrip) "RETURN" else "ONEWAY", optionA, optionB, optionC, optionD).joinToString("|")
                UtilityCategory.MOVIE, UtilityCategory.HOTEL -> listOf(optionA, optionB, optionC, optionD).joinToString("|")
                else -> reference
            }
            val ready = when (selected) {
                UtilityCategory.FLIGHT -> optionA.isNotBlank() && optionB.isNotBlank() && optionC.isNotBlank() && (!roundTrip || optionD.isNotBlank())
                UtilityCategory.MOVIE, UtilityCategory.HOTEL -> listOf(optionA, optionB, optionC, optionD).all { it.isNotBlank() }
                UtilityCategory.MOBILE_TOPUP -> reference.length in 10..11
                else -> reference.isNotBlank()
            }
            Button(enabled = ready, onClick = { scope.launch {
                    message = null
                    when (val result = prepare.prepare(customerId, selected, preparedReference)) {
                        is AppResult.Success -> quote = result.value
                        is AppResult.Failure -> message = "Không tìm thấy khoản cần thanh toán hoặc dịch vụ chưa khả dụng"
                    }
            } }) { Text("Kiểm tra hóa đơn/đặt chỗ") }
        } else {
            val payable = quote!!
            Text("Mã: ${payable.reference}")
            Text("Số tiền: ${payable.amount.display()}")
            Text("Tài khoản nguồn")
            checking.filter { it.ownerId == customerId }.forEach { account ->
                OutlinedButton(onClick = { sourceId = account.id }, modifier = Modifier.fillMaxWidth()) {
                    Text((if (sourceId == account.id) "✓  " else "") + account.number + " · " + account.balance.display())
                }
            }
            Button(enabled = source != null && source.balance.minorUnits >= payable.amount.minorUnits,
                onClick = {
                    val id = TransactionId(UUID.randomUUID().toString())
                    challenge = AuthChallenge(id, customerId, payable.amount, newDevice,
                        "${selected.name}:${payable.reference}:${payable.amount.minorUnits}:${source!!.id}:${id.value}")
                }) { Text("Tiếp tục xác thực") }
            TextButton(onClick = { quote = null; sourceId = null }) { Text("Sửa thông tin") }
        }
        message?.let { Text(it) }
        TextButton(onClick = { category = null }) { Text("Về tiện ích") }
    }
}
