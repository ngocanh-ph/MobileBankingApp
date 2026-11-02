package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.ChatIntent;
import com.example.mobilebanking.domain.repository.service.LlmIntentClient;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Lớp LLM chưa nối: luôn không phân loại được, chatbot dùng câu trả lời "chưa hiểu" kèm gợi ý. */
public final class NoopLlmClient implements LlmIntentClient {

    @Nullable
    @Override
    public ChatIntent classify(@NonNull String sanitizedQuestion) {
        return null;
    }
}
