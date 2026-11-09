package com.example.mobilebanking.presentation.feature.chatbot;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.mobilebanking.databinding.ItemChatBotBinding;
import com.example.mobilebanking.databinding.ItemChatRowBinding;
import com.example.mobilebanking.databinding.ItemChatTypingBinding;
import com.example.mobilebanking.databinding.ItemChatUserBinding;
import com.example.mobilebanking.domain.service.chatbot.ChatLink;
import com.example.mobilebanking.domain.service.chatbot.ChatReply;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Danh sách bong bóng: người dùng (tím), trợ lý (trắng, có thể kèm bảng số liệu và nút dẫn tới màn hình) và đang soạn. */
class ChatAdapter extends ListAdapter<ChatMessage, RecyclerView.ViewHolder> {

    private static final int TYPE_USER = 0;
    private static final int TYPE_BOT = 1;
    private static final int TYPE_TYPING = 2;
    private static final long DOT_PERIOD_MS = 600;
    private static final float DOT_MIN_ALPHA = 0.3f;

    private final BiConsumer<ChatLink, String> onLink;

    ChatAdapter(@NonNull BiConsumer<ChatLink, String> onLink) {
        super(new DiffUtil.ItemCallback<ChatMessage>() {
            @Override
            public boolean areItemsTheSame(@NonNull ChatMessage a, @NonNull ChatMessage b) {
                return a.id == b.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull ChatMessage a, @NonNull ChatMessage b) {
                return a.id == b.id;
            }
        });
        this.onLink = onLink;
    }

    @Override
    public int getItemViewType(int position) {
        switch (getItem(position).kind) {
            case USER:
                return TYPE_USER;
            case TYPING:
                return TYPE_TYPING;
            default:
                return TYPE_BOT;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_USER) {
            return new UserHolder(ItemChatUserBinding.inflate(inflater, parent, false));
        }
        if (viewType == TYPE_TYPING) {
            return new TypingHolder(ItemChatTypingBinding.inflate(inflater, parent, false));
        }
        return new BotHolder(ItemChatBotBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ChatMessage message = getItem(position);
        if (holder instanceof UserHolder) {
            ((UserHolder) holder).binding.tvText.setText(message.text);
        } else if (holder instanceof BotHolder) {
            bindBot((BotHolder) holder, message);
        }
    }

    private void bindBot(@NonNull BotHolder holder, @NonNull ChatMessage message) {
        ItemChatBotBinding binding = holder.binding;
        binding.tvText.setText(message.text);
        binding.rows.removeAllViews();
        binding.rows.setVisibility(message.rows.isEmpty() ? View.GONE : View.VISIBLE);
        LayoutInflater inflater = LayoutInflater.from(binding.getRoot().getContext());
        for (ChatReply.Row row : message.rows) {
            ItemChatRowBinding rowBinding = ItemChatRowBinding.inflate(inflater, binding.rows, false);
            rowBinding.tvLabel.setText(row.getLabel());
            rowBinding.tvValue.setText(row.getValue());
            binding.rows.addView(rowBinding.getRoot());
        }
        if (message.link != null && message.linkLabel != null) {
            binding.btnLink.setVisibility(View.VISIBLE);
            binding.btnLink.setText(message.linkLabel);
            final ChatLink link = message.link;
            final String linkArg = message.linkArg;
            binding.btnLink.setOnClickListener(v -> onLink.accept(link, linkArg));
        } else {
            binding.btnLink.setVisibility(View.GONE);
            binding.btnLink.setOnClickListener(null);
        }
    }

    @Override
    public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
        if (holder instanceof TypingHolder) {
            ((TypingHolder) holder).start();
        }
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull RecyclerView.ViewHolder holder) {
        if (holder instanceof TypingHolder) {
            ((TypingHolder) holder).stop();
        }
    }

    static class UserHolder extends RecyclerView.ViewHolder {
        final ItemChatUserBinding binding;

        UserHolder(@NonNull ItemChatUserBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    static class BotHolder extends RecyclerView.ViewHolder {
        final ItemChatBotBinding binding;

        BotHolder(@NonNull ItemChatBotBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    /** Ba chấm nhấp nháy lệch pha khi trợ lý đang soạn. */
    static class TypingHolder extends RecyclerView.ViewHolder {
        private final List<Animator> animators = new ArrayList<>();
        private final ItemChatTypingBinding binding;

        TypingHolder(@NonNull ItemChatTypingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void start() {
            stop();
            View[] dots = {binding.dot1, binding.dot2, binding.dot3};
            for (int i = 0; i < dots.length; i++) {
                ObjectAnimator animator = ObjectAnimator.ofFloat(dots[i], View.ALPHA, 1f, DOT_MIN_ALPHA, 1f);
                animator.setDuration(DOT_PERIOD_MS);
                animator.setStartDelay(i * (DOT_PERIOD_MS / 3));
                animator.setRepeatCount(ObjectAnimator.INFINITE);
                animator.start();
                animators.add(animator);
            }
        }

        void stop() {
            for (Animator animator : animators) {
                animator.cancel();
            }
            animators.clear();
        }
    }
}
