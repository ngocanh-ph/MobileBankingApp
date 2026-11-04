package com.mavbank.feature.transactionauth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.mavbank.core.common.AppResult
import com.mavbank.core.model.TransactionId
import com.mavbank.domain.security.AuthChallenge
import com.mavbank.domain.security.AuthStep
import com.mavbank.domain.security.TransactionAuthCoordinator
import kotlinx.coroutines.launch

/** Shared authentication surface; each business feature retains its own submit use case. */
@Composable
fun TransactionAuthFlow(
    challenge: AuthChallenge,
    coordinator: TransactionAuthCoordinator,
    currentRevision: String,
    captureFace: suspend () -> AppResult<String>,
    submit: suspend (TransactionId) -> AppResult<Unit>,
    onCancel: () -> Unit,
    onResult: (AppResult<AuthStep>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember(challenge) { mutableStateOf(AuthStep.REVIEW) }
    var error by remember(challenge) { mutableStateOf<String?>(null) }
    var succeeded by remember(challenge) { mutableStateOf(false) }
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (step) {
            AuthStep.REVIEW -> {
                Text("Kiểm tra thông tin giao dịch")
                Text("Số tiền: ${challenge.amount.minorUnits / 100} ${challenge.amount.currency}")
                Button(onClick = { scope.launch {
                    when (val result = coordinator.review(challenge)) {
                        is AppResult.Success -> step = result.value
                        is AppResult.Failure -> error = "Không thể xác định yêu cầu xác thực"
                    }
                } }) { Text("Xác nhận") }
            }
            AuthStep.FACE -> {
                Text("Xác thực khuôn mặt")
                Button(onClick = { scope.launch {
                    when (val capture = captureFace()) {
                        is AppResult.Failure -> error = "Không thể xác minh khuôn mặt"
                        is AppResult.Success -> when (val result = coordinator.face(capture.value)) {
                            is AppResult.Success -> step = result.value
                            is AppResult.Failure -> error = "Khuôn mặt không khớp"
                        }
                    }
                } }) { Text("Bắt đầu quét") }
            }
            AuthStep.SMART_OTP -> {
                var pin by remember(challenge) { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                    title = { Text("Smart OTP") },
                    text = { OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("PIN 6 số") }, visualTransformation = PasswordVisualTransformation()) },
                    confirmButton = { Button(enabled = pin.length == 6, onClick = { scope.launch {
                        step = AuthStep.SUBMITTING
                        val result = coordinator.otp(pin, currentRevision, submit)
                        when (result) {
                            is AppResult.Success -> { succeeded = true; step = AuthStep.RESULT; onResult(result) }
                            is AppResult.Failure -> { step = coordinator.step; error = "Xác thực hoặc giao dịch thất bại"; if (step == AuthStep.RESULT) onResult(result) }
                        }
                    } }) { Text("Xác thực") } },
                    dismissButton = { TextButton(onClick = { coordinator.cancel(); onCancel() }) { Text("Hủy") } }
                )
            }
            AuthStep.SUBMITTING -> Text("Đang xử lý giao dịch…")
            AuthStep.RESULT -> Text(if (succeeded) "Giao dịch thành công" else "Giao dịch thất bại")
        }
        if (error != null) Text(error!!)
        if (step == AuthStep.REVIEW || step == AuthStep.FACE) TextButton(onClick = { coordinator.cancel(); onCancel() }) { Text("Hủy") }
    }
}
