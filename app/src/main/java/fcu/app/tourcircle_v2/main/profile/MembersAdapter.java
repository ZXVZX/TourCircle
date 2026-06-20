package fcu.app.tourcircle_v2.main.profile;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.User;

public class MembersAdapter extends RecyclerView.Adapter<MembersAdapter.ViewHolder> {

    public interface OnMemberClickListener {
        void onClick(User user);
    }

    private final List<User> members;
    private final String myUid;
    private final OnMemberClickListener profileListener;
    private final OnMemberClickListener chatListener;
    private final OnMemberClickListener locateListener;

    public MembersAdapter(List<User> members, String myUid,
                          OnMemberClickListener profileListener,
                          OnMemberClickListener chatListener,
                          OnMemberClickListener locateListener) {
        this.members = members;
        this.myUid = myUid;
        this.profileListener = profileListener;
        this.chatListener = chatListener;
        this.locateListener = locateListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_member, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        User user = members.get(position);
        boolean isMe = user.uid != null && user.uid.equals(myUid);

        holder.tvName.setText(user.displayName != null ? user.displayName : "未知");
        holder.tvRole.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
        holder.tvMeBadge.setVisibility(isMe ? View.VISIBLE : View.GONE);

        if (user.lastLocationUpdate > 0) {
            long min = (System.currentTimeMillis() - user.lastLocationUpdate) / 60000;
            holder.tvLocation.setText(min < 1 ? "剛剛更新" : min + " 分鐘前更新");
        } else {
            holder.tvLocation.setText("未分享位置");
        }

        holder.itemView.setOnClickListener(v -> {
            if (profileListener != null) profileListener.onClick(user);
        });

        if (isMe) {
            holder.btnChat.setVisibility(View.GONE);
            holder.btnLocateMember.setVisibility(View.GONE);
        } else {
            holder.btnChat.setVisibility(View.VISIBLE);
            holder.btnLocateMember.setVisibility(View.VISIBLE);

            holder.btnChat.setOnClickListener(v -> {
                if (chatListener != null) chatListener.onClick(user);
            });
            holder.btnLocateMember.setOnClickListener(v -> {
                if (locateListener != null) locateListener.onClick(user);
            });
        }
    }

    @Override
    public int getItemCount() { return members.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvRole, tvMeBadge, tvLocation;
        ImageButton btnChat, btnLocateMember;

        ViewHolder(View v) {
            super(v);
            tvName = v.findViewById(R.id.tv_name);
            tvRole = v.findViewById(R.id.tv_role);
            tvMeBadge = v.findViewById(R.id.tv_me_badge);
            tvLocation = v.findViewById(R.id.tv_location);
            btnChat = v.findViewById(R.id.btn_chat);
            btnLocateMember = v.findViewById(R.id.btn_locate_member);
        }
    }
}
