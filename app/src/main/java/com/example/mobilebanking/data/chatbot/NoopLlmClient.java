package com.example.mobilebanking.data.chatbot;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.port.LlmIntentClient;
import com.example.mobilebanking.domain.service.chatbot.ChatIntent;

/** Lớp LLM chưa nối: luôn không phân loại được, chatbot dùng câu trả lời "chưa hiểu" kèm gợi ý. */
public final class NoopLlmClient implements LlmIntentClient {

    @Nullable
    @Override
    public ChatIntent classify(@NonNull String sanitizedQuestion) {
        return null;
    }
}
