package com.example.mobilebanking.presentation.feature.chatbot;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.service.chatbot.ChatLink;
import com.example.mobilebanking.domain.service.chatbot.ChatReply;

import java.util.Collections;
import java.util.List;

/** Một bong bóng trong cuộc trò chuyện (chỉ giữ trong bộ nhớ). */
final class ChatMessage {

    enum Kind { USER, BOT, TYPING }

    final long id;
    final Kind kind;
    final String text;
    final List<ChatReply.Row> rows;
    @Nullable
    final ChatLink link;
    @Nullable
    final String linkLabel;
    @Nullable
    final String linkArg;

    private ChatMessage(long id, @NonNull Kind kind, @NonNull String text, @NonNull List<ChatReply.Row> rows,
                        @Nullable ChatLink link, @Nullable String linkLabel, @Nullable String linkArg) {
        this.linkArg = linkArg;
        this.id = id;
        this.kind = kind;
        this.text = text;
        this.rows = rows;
        this.link = link;
        this.linkLabel = linkLabel;
    }

    static ChatMessage user(long id, @NonNull String text) {
        return new ChatMessage(id, Kind.USER, text, Collections.<ChatReply.Row>emptyList(), null, null, null);
    }

    static ChatMessage bot(long id, @NonNull ChatReply reply) {
        return new ChatMessage(id, Kind.BOT, reply.getContent(), reply.getRows(), reply.getLink(),
                reply.getLinkLabel(), reply.getLinkArg());
    }

    static ChatMessage typing(long id) {
        return new ChatMessage(id, Kind.TYPING, "", Collections.<ChatReply.Row>emptyList(), null, null, null);
    }
}
