package com.example.mobilebanking.domain.service.chatbot;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Câu trả lời của chatbot: nội dung, bảng số liệu tùy chọn (như bảng lãi suất trong Figma) và nút dẫn tới màn hình. */
public final class ChatReply {

    /** Một dòng "nhãn - giá trị" trong bảng số liệu. */
    public static final class Row {
        private final String label;
        private final String value;

        public Row(@NonNull String label, @NonNull String value) {
            this.label = label;
            this.value = value;
        }

        @NonNull
        public String getLabel() {
            return label;
        }

        @NonNull
        public String getValue() {
            return value;
        }
    }

    private final ChatIntent intent;
    private final String content;
    private final List<Row> rows;
    private final ChatLink link;
    private final String linkLabel;
    private final String linkArg;

    public ChatReply(@NonNull ChatIntent intent, @NonNull String content, @NonNull List<Row> rows,
                     @Nullable ChatLink link, @Nullable String linkLabel) {
        this(intent, content, rows, link, linkLabel, null);
    }

    public ChatReply(@NonNull ChatIntent intent, @NonNull String content, @NonNull List<Row> rows,
                     @Nullable ChatLink link, @Nullable String linkLabel, @Nullable String linkArg) {
        this.linkArg = linkArg;
        this.intent = intent;
        this.content = content;
        this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
        this.link = link;
        this.linkLabel = linkLabel;
    }

    public static ChatReply text(@NonNull ChatIntent intent, @NonNull String content) {
        return new ChatReply(intent, content, Collections.<Row>emptyList(), null, null);
    }

    /** Trả lời có bảng số liệu nhưng không có nút dẫn tới màn hình khác. */
    public static ChatReply withRows(@NonNull ChatIntent intent, @NonNull String content, @NonNull List<Row> rows) {
        return new ChatReply(intent, content, rows, null, null);
    }

    public static ChatReply withLink(@NonNull ChatIntent intent, @NonNull String content, @NonNull List<Row> rows,
                                     @NonNull ChatLink link, @NonNull String linkLabel) {
        return new ChatReply(intent, content, rows, link, linkLabel);
    }

    /** Đường dẫn kèm tham số: link có tham số (số tài khoản) thì chatbot đặt vào đây, ngược lại null. */
    public static ChatReply withLink(@NonNull ChatIntent intent, @NonNull String content, @NonNull List<Row> rows,
                                     @NonNull ChatLink link, @NonNull String linkLabel, @Nullable String linkArg) {
        return new ChatReply(intent, content, rows, link, linkLabel, linkArg);
    }

    @Nullable
    public String getLinkArg() {
        return linkArg;
    }

    @NonNull
    public ChatIntent getIntent() {
        return intent;
    }

    @NonNull
    public String getContent() {
        return content;
    }

    @NonNull
    public List<Row> getRows() {
        return rows;
    }

    @Nullable
    public ChatLink getLink() {
        return link;
    }

    @Nullable
    public String getLinkLabel() {
        return linkLabel;
    }
}
