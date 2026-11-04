package com.mavbank.feature.customer.chatbot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mavbank.domain.chatbot.CustomerAssistant
import com.mavbank.domain.chatbot.CustomerDestination

@Composable
fun ChatbotScreen(onNavigate: (CustomerDestination) -> Unit, onBack: () -> Unit) {
    val assistant = remember { CustomerAssistant() }
    var question by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf(assistant.reply("")) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Trợ lý MAV", style = MaterialTheme.typography.headlineSmall)
        Text("Hỏi về tài khoản, tiện ích, lịch sử hoặc chi nhánh.")
        OutlinedTextField(question, { question = it.take(200) }, label = { Text("Nhập câu hỏi") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { reply = assistant.reply(question) }, enabled = question.isNotBlank()) { Text("Gửi") }
        Card(Modifier.fillMaxWidth()) { Text(reply.text, Modifier.padding(16.dp)) }
        reply.destination?.let { destination ->
            Button(onClick = { onNavigate(destination) }) { Text("Mở màn hình") }
        }
        TextButton(onClick = onBack) { Text("Về tiện ích") }
    }
}
