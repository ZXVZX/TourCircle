package fcu.app.tourcircle_v2.main.tasks;

import android.graphics.Paint;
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
import fcu.app.tourcircle_v2.model.Transaction;

public class LedgerAdapter extends RecyclerView.Adapter<LedgerAdapter.ViewHolder> {

    public interface OnTransactionClickListener {
        void onClick(Transaction tx);
    }

    private final List<Transaction> transactions;
    private final String myUid;
    private final OnTransactionClickListener listener;
    private final SimpleDateFormat sdf = new SimpleDateFormat("MM/dd HH:mm", Locale.getDefault());

    public LedgerAdapter(List<Transaction> transactions, String myUid,
                         OnTransactionClickListener listener) {
        this.transactions = transactions;
        this.myUid = myUid;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Transaction tx = transactions.get(position);

        holder.tvTitle.setText(tx.title);
        holder.tvAmount.setText(String.format("-$%.0f", tx.amount));
        holder.tvTime.setText(sdf.format(new Date(tx.timestamp)));

        // Payer line: show custom amounts if available
        if (tx.memberAmounts != null && !tx.memberAmounts.isEmpty()) {
            holder.tvPayer.setText("付款：" + tx.payerName + " · 自訂分攤");
        } else {
            holder.tvPayer.setText("付款：" + tx.payerName + " · " + tx.splitCount + " 人平分");
        }

        // Settled style: strikethrough + dimmed
        if (tx.settled) {
            holder.tvTitle.setPaintFlags(
                    holder.tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvAmount.setPaintFlags(
                    holder.tvAmount.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.itemView.setAlpha(0.4f);
            holder.tvAmount.setTextColor(0xFF9E9E9E);
        } else {
            holder.tvTitle.setPaintFlags(
                    holder.tvTitle.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvAmount.setPaintFlags(
                    holder.tvAmount.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            holder.itemView.setAlpha(1f);
            holder.tvAmount.setTextColor(0xFF212121);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(tx);
        });
    }

    @Override
    public int getItemCount() { return transactions.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvAmount, tvPayer, tvTime;
        ViewHolder(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tv_title);
            tvAmount = v.findViewById(R.id.tv_amount);
            tvPayer = v.findViewById(R.id.tv_payer);
            tvTime = v.findViewById(R.id.tv_time);
        }
    }
}
