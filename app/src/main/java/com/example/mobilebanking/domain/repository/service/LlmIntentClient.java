package com.example.mobilebanking.domain.repository.service;

import com.example.mobilebanking.domain.model.service.ChatIntent;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Lớp 2 của chatbot (Architecture mục 6): khi luật không hiểu thì nhờ LLM phân loại ý định. LLM chỉ được trả về một
 * {@link ChatIntent}, không được chạm dữ liệu tài khoản. Câu hỏi đưa vào đã được {@link ChatbotEngine} che mọi dãy chữ số;
 * bản cài đặt thật (Gemini free tier, xem docs/BACKLOG.md) không được gửi thêm bất kỳ dữ liệu người dùng thật nào.
 */
public interface LlmIntentClient {

    /** Trả về ý định, hoặc null nếu không phân loại được (mất mạng, hết hạn mức, không hiểu...). */
    @Nullable
    ChatIntent classify(@NonNull String sanitizedQuestion);
}
