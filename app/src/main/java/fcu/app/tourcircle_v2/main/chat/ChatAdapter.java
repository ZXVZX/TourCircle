package fcu.app.tourcircle_v2.main.chat;

import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.Message;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_SENT = 0;
    private static final int TYPE_RECEIVED = 1;

    private static final int[] AVATAR_COLORS = {
            0xFF1565C0, 0xFF2E7D32, 0xFFBF360C,
            0xFF4A148C, 0xFF006064, 0xFF880E4F
    };

    private final List<Message> messages;
    private final String myUid;
    private final SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public ChatAdapter(List<Message> messages, String myUid) {
        this.messages = messages;
        this.myUid = myUid;
    }

    @Override
    public int getItemViewType(int position) {
        return messages.get(position).senderId.equals(myUid) ? TYPE_SENT : TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_SENT) {
            View v = inflater.inflate(R.layout.item_message_sent, parent, false);
            return new SentViewHolder(v);
        } else {
            View v = inflater.inflate(R.layout.item_message_received, parent, false);
            return new ReceivedViewHolder(v);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message msg = messages.get(position);
        String time = sdf.format(new Date(msg.timestamp));
        if (holder instanceof SentViewHolder) {
            ((SentViewHolder) holder).tvText.setText(msg.text);
            ((SentViewHolder) holder).tvTime.setText(time);
        } else {
            ReceivedViewHolder rv = (ReceivedViewHolder) holder;
            rv.tvSender.setText(msg.senderName);
            rv.tvText.setText(msg.text);
            rv.tvTime.setText(time);
            bindAvatar(rv.tvAvatar, msg.senderName);
        }
    }

    private void bindAvatar(TextView tvAvatar, String name) {
        String initial = (name != null && !name.isEmpty())
                ? name.substring(0, 1).toUpperCase(Locale.getDefault()) : "?";
        tvAvatar.setText(initial);

        int colorIndex = (name != null) ? Math.abs(name.hashCode()) % AVATAR_COLORS.length : 0;
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(AVATAR_COLORS[colorIndex]);
        tvAvatar.setBackground(circle);
    }

    @Override
    public int getItemCount() { return messages.size(); }

    static class SentViewHolder extends RecyclerView.ViewHolder {
        TextView tvText, tvTime;
        SentViewHolder(View v) {
            super(v);
            tvText = v.findViewById(R.id.tv_text);
            tvTime = v.findViewById(R.id.tv_time);
        }
    }

    static class ReceivedViewHolder extends RecyclerView.ViewHolder {
        TextView tvAvatar, tvSender, tvText, tvTime;
        ReceivedViewHolder(View v) {
            super(v);
            tvAvatar = v.findViewById(R.id.tv_avatar);
            tvSender = v.findViewById(R.id.tv_sender);
            tvText = v.findViewById(R.id.tv_text);
            tvTime = v.findViewById(R.id.tv_time);
        }
    }
}
