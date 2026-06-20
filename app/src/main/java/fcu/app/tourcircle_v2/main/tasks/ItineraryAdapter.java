package fcu.app.tourcircle_v2.main.tasks;

import android.content.Intent;
import android.graphics.Paint;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.database.FirebaseDatabase;

import java.util.Calendar;
import java.util.List;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.ItineraryItem;

public class ItineraryAdapter extends RecyclerView.Adapter<ItineraryAdapter.ViewHolder> {

    private final List<ItineraryItem> items;
    private final String groupId;

    public ItineraryAdapter(List<ItineraryItem> items, String groupId) {
        this.items = items;
        this.groupId = groupId;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_itinerary, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ItineraryItem item = items.get(position);

        holder.tvTime.setText(item.time != null ? item.time : "");
        holder.tvTitle.setText(item.title);

        if (item.locationName != null && !item.locationName.isEmpty()) {
            holder.tvLocation.setText("📍 " + item.locationName);
            holder.tvLocation.setVisibility(View.VISIBLE);
            holder.tvLocation.setOnClickListener(v -> {
                try {
                    String query = Uri.encode(item.locationName);
                    Intent intent = new Intent(Intent.ACTION_VIEW,
                            Uri.parse("geo:0,0?q=" + query));
                    v.getContext().startActivity(intent);
                } catch (Exception e) {
                    android.widget.Toast.makeText(v.getContext(),
                            "無法開啟地圖", android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            holder.tvLocation.setVisibility(View.GONE);
            holder.tvLocation.setOnClickListener(null);
        }

        if (item.description != null && !item.description.isEmpty()) {
            holder.tvDesc.setText(item.description);
            holder.tvDesc.setVisibility(View.VISIBLE);
        } else {
            holder.tvDesc.setVisibility(View.GONE);
        }

        // Completed styling
        if (item.completed) {
            holder.dot.setBackgroundResource(R.drawable.bg_dot_done);
            holder.tvTitle.setPaintFlags(holder.tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvTime.setAlpha(0.4f);
            holder.card.setStrokeWidth(0);
            holder.card.setCardBackgroundColor(0xFFF5F5F5);
        } else {
            holder.dot.setBackgroundResource(R.drawable.bg_dot_active);
            holder.tvTitle.setPaintFlags(holder.tvTitle.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvTime.setAlpha(1f);
            holder.card.setCardBackgroundColor(0xFFFFFFFF);

            // Highlight current item
            if (isCurrentItem(item)) {
                holder.card.setStrokeColor(0xFF1B6B3A);
                holder.card.setStrokeWidth(3);
            } else {
                holder.card.setStrokeWidth(0);
            }
        }

        // Prevent listener firing during bind
        holder.cbDone.setOnCheckedChangeListener(null);
        holder.cbDone.setChecked(item.completed);
        holder.cbDone.setOnCheckedChangeListener((btn, checked) -> {
            item.completed = checked;
            if (groupId != null && item.itemId != null) {
                FirebaseDatabase.getInstance().getReference("itinerary")
                        .child(groupId).child(item.itemId).child("completed").setValue(checked);
            }
            notifyItemChanged(holder.getAdapterPosition());
        });
    }

    private boolean isCurrentItem(ItineraryItem item) {
        if (item.time == null || item.time.isEmpty()) return false;
        try {
            Calendar now = Calendar.getInstance();
            int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
            String[] p = item.time.split(":");
            int itemMin = Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
            int diff = itemMin - nowMin;
            return diff >= -60 && diff <= 30;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvTime, tvLocation, tvDesc;
        CheckBox cbDone;
        View dot;
        MaterialCardView card;

        ViewHolder(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tv_title);
            tvTime = v.findViewById(R.id.tv_time);
            tvLocation = v.findViewById(R.id.tv_location);
            tvDesc = v.findViewById(R.id.tv_desc);
            cbDone = v.findViewById(R.id.cb_done);
            dot = v.findViewById(R.id.dot);
            card = v.findViewById(R.id.card_item);
        }
    }
}
