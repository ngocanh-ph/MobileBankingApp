package com.mavbank.feature.customer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.mavbank.core.common.AppError
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.Money
import com.mavbank.core.model.TransactionId
import com.mavbank.core.model.UserId
import com.mavbank.domain.banking.CheckingAccount
import com.mavbank.domain.banking.MoneyCommand
import com.mavbank.domain.banking.MoneyCommandGateway
import com.mavbank.domain.banking.SavingsAccount
import com.mavbank.domain.banking.SavingsWithdrawalRules
import com.mavbank.domain.security.AuthChallenge
import com.mavbank.domain.security.AuthStep
import com.mavbank.domain.security.SecurityGateway
import com.mavbank.domain.security.TransactionAuthCoordinator
import com.mavbank.domain.security.TransactionAuthPolicy
import com.mavbank.feature.transactionauth.TransactionAuthFlow
import java.util.UUID

@Composable
fun SavingsWithdrawal(
    customerId: UserId,
    savingsId: String?,
    savings: List<SavingsAccount>,
    checking: List<CheckingAccount>,
    commands: MoneyCommandGateway,
    security: SecurityGateway,
    policy: TransactionAuthPolicy,
    newDevice: Boolean,
    onDone: () -> Unit
) {
    val source = savings.firstOrNull { it.id == savingsId && it.ownerId == customerId && it.status == "ACTIVE" }
    var amountText by remember(savingsId) { mutableStateOf("") }
    var destinationId by remember(savingsId) { mutableStateOf<String?>(null) }
    var review by remember(savingsId) { mutableStateOf(false) }
    var challenge by remember(savingsId) { mutableStateOf<AuthChallenge?>(null) }
    var result by remember(savingsId) { mutableStateOf<String?>(null) }
    val coordinator = remember(policy, security, savingsId) { TransactionAuthCoordinator(policy, security) }
    val deviceId = remember { "android-session-" + UUID.randomUUID().toString() }
    val destination = checking.firstOrNull { it.id == destinationId && it.ownerId == customerId }
    val amount = source?.let { SavingsWithdrawalRules.amount(amountText, it.principal) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Rút tiết kiệm", style = MaterialTheme.typography.headlineSmall)
        if (source == null) {
            Text("Sổ tiết kiệm không khả dụng")
            TextButton(onClick = onDone) { Text("Quay lại") }
            return@Column
        }
        if (result != null) {
            Text(result!!, style = MaterialTheme.typography.titleLarge)
            Button(onClick = onDone) { Text("Về tài khoản") }
            return@Column
        }
        if (challenge != null && amount != null && destination != null) {
            TransactionAuthFlow(
                challenge = challenge!!,
                coordinator = coordinator,
                currentRevision = challenge!!.revision,
                captureFace = { AppResult.Failure(AppError.Unavailable) },
                submit = { id ->
                    val command = MoneyCommand.SavingsWithdrawal(id, customerId, deviceId, source.id, destination.id, amount)
                    val submitted = if (SavingsWithdrawalRules.valid(source, destination, customerId, amount))
                        commands.submit(command) else AppResult.Failure(AppError.Unauthorized)
                    when (submitted) {
                        is AppResult.Success -> AppResult.Success(Unit)
                        is AppResult.Failure -> submitted
                    }
                },
                onCancel = { challenge = null },
                onResult = { auth ->
                    result = if (auth is AppResult.Success && auth.value == AuthStep.RESULT)
                        "Rút tiết kiệm thành công"
                    else "Rút tiết kiệm thất bại hoặc chưa khả dụng"
                }
            )
            return@Column
        }
        Text("Sổ tiết kiệm: " + source.id)
        Text("Số dư gốc: " + source.principal.display())
        if (!review) {
            OutlinedTextField(amountText, { amountText = it.filter(Char::isDigit).take(15) },
                label = { Text("Số tiền rút (VND)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth())
            if (amountText.isNotBlank() && amount == null) Text("Số tiền phải lớn hơn 0 và không vượt số dư sổ")
            Text("Chọn tài khoản thanh toán nhận")
            checking.filter { it.ownerId == customerId }.forEach { account ->
                OutlinedButton(onClick = { destinationId = account.id }, modifier = Modifier.fillMaxWidth()) {
                    Text((if (destinationId == account.id) "✓  " else "") + account.number + " · " + account.balance.display())
                }
            }
            Button(onClick = { review = true }, enabled = amount != null && destination != null) { Text("Kiểm tra thông tin") }
        } else {
            Text("Kiểm tra thông tin rút tiết kiệm", style = MaterialTheme.typography.titleMedium)
            Text("Sổ: " + source.id)
            Text("Số tiền: " + amount?.display())
            Text("Tài khoản nhận: " + destination?.number)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { review = false }) { Text("Sửa") }
                Button(enabled = amount != null && destination != null, onClick = {
                    val id = TransactionId(UUID.randomUUID().toString())
                    challenge = AuthChallenge(id, customerId, amount!!, newDevice,
                        source.id + ":" + destination!!.id + ":" + amount.minorUnits + ":" + id.value)
                }) { Text("Tiếp tục xác thực") }
            }
        }
    }
}
