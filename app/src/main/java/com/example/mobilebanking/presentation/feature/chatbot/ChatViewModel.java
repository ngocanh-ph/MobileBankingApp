package com.example.mobilebanking.presentation.feature.chatbot;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.domain.service.chatbot.ChatReply;
import com.example.mobilebanking.domain.service.chatbot.ChatbotEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cuộc trò chuyện với trợ lý. Lịch sử chỉ nằm trong bộ nhớ của ViewModel (mất khi rời màn hình), không lưu và không gửi
 * đi đâu. Mọi thay đổi danh sách diễn ra ở main thread; tính câu trả lời chạy ở luồng nền.
 */
public class ChatViewModel extends ViewModel {

    private static final long TYPING_DELAY_MS = 700;
    private static final int MAX_LENGTH = 300;

    private final ChatbotEngine engine;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<ChatMessage> messages = new ArrayList<>();
    private final MutableLiveData<List<ChatMessage>> live = new MutableLiveData<>();
    private long nextId = 1;
    private boolean waiting;

    public ChatViewModel(@NonNull ChatbotEngine engine) {
        this.engine = engine;
        messages.add(ChatMessage.bot(nextId++, engine.welcome()));
        publish();
    }

    @NonNull
    LiveData<List<ChatMessage>> getMessages() {
        return live;
    }

    /** Gửi một câu hỏi; bỏ qua câu rỗng hoặc khi trợ lý đang soạn câu trả lời trước. */
    void send(@NonNull String raw) {
        String text = raw.trim();
        if (text.isEmpty() || waiting) {
            return;
        }
        if (text.length() > MAX_LENGTH) {
            text = text.substring(0, MAX_LENGTH);
        }
        waiting = true;
        final String question = text;
        messages.add(ChatMessage.user(nextId++, question));
        final long typingId = nextId++;
        messages.add(ChatMessage.typing(typingId));
        publish();
        executor.execute(() -> {
            ChatReply reply = engine.reply(question);
            // Chờ một nhịp để có cảm giác trợ lý đang soạn câu trả lời
            main.postDelayed(() -> {
                removeById(typingId);
                messages.add(ChatMessage.bot(nextId++, reply));
                waiting = false;
                publish();
            }, TYPING_DELAY_MS);
        });
    }

    private void removeById(long id) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).id == id) {
                messages.remove(i);
                return;
            }
        }
    }

    private void publish() {
        live.setValue(new ArrayList<>(messages));
    }

    @Override
    protected void onCleared() {
        main.removeCallbacksAndMessages(null);
        executor.shutdownNow();
    }
}
