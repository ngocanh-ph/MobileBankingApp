package com.example.mobilebanking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
fun SecurityPage(title: String, message: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        if (message != null) Text(message)
        content()
    }
}

@Composable
fun LoginPage(onLogin: (String, String) -> Unit, error: String?) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    SecurityPage("Đăng nhập MAV Bank", error) {
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it }, label = { Text("Mật khẩu") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        Button(onClick = { onLogin(email, password) }, enabled = email.isNotBlank() && password.isNotBlank()) { Text("Đăng nhập") }
        if (BuildConfig.FLAVOR == "demo") Text("Demo: customer@mavbank.demo hoặc officer@mavbank.demo · mật khẩu demo123456")
    }
}

@Composable
fun OtpSetupPage(onSave: (String, String) -> Unit, message: String?, onBack: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    SecurityPage("Thiết lập Smart OTP", message) {
        OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("PIN 6 số") }, visualTransformation = PasswordVisualTransformation())
        OutlinedTextField(confirmation, { confirmation = it.filter(Char::isDigit).take(6) }, label = { Text("Nhập lại PIN") }, visualTransformation = PasswordVisualTransformation())
        Button(onClick = { onSave(pin, confirmation) }) { Text("Lưu PIN") }
        TextButton(onClick = onBack) { Text("Quay lại") }
    }
}

/** Dialog owns the input focus and cannot be dismissed into an active background action. */
@Composable
fun SmartOtpModal(onConfirm: (String) -> Unit, onCancel: () -> Unit, error: String?) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Xác thực Smart OTP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Nhập PIN để hoàn tất giao dịch")
                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) }, label = { Text("PIN Smart OTP") }, visualTransformation = PasswordVisualTransformation())
                if (error != null) Text(error)
            }
        },
        confirmButton = { Button(onClick = { onConfirm(pin) }, enabled = pin.length == 6) { Text("Xác thực") } },
        dismissButton = { OutlinedButton(onClick = onCancel) { Text("Hủy") } }
    )
}
