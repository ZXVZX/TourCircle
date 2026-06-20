package fcu.app.tourcircle_v2.main.tasks;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.Transaction;

public class LedgerActivity extends AppCompatActivity {

    private RecyclerView recyclerTransactions;
    private TextView tvTotal, tvMyContrib, tvDebt;
    private LedgerAdapter adapter;
    private List<Transaction> transactions = new ArrayList<>();
    private String groupId;
    private String myUid;
    private final Map<String, String> memberNames = new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ledger);

        groupId = getIntent().getStringExtra("groupId");
        myUid = FirebaseAuth.getInstance().getUid();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        tvTotal = findViewById(R.id.tv_total);
        tvMyContrib = findViewById(R.id.tv_my_contrib);
        tvDebt = findViewById(R.id.tv_debt);

        recyclerTransactions = findViewById(R.id.recycler_transactions);
        recyclerTransactions.setLayoutManager(new LinearLayoutManager(this));
        adapter = new LedgerAdapter(transactions, myUid, this::showTransactionDetail);
        recyclerTransactions.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fab_add);
        fab.setOnClickListener(v -> showAddDialog());

        loadMembers();
        loadTransactions();
    }

    private void loadMembers() {
        FirebaseDatabase.getInstance().getReference("groups").child(groupId).child("members")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        memberNames.clear();
                        for (DataSnapshot s : snapshot.getChildren()) {
                            String uid = s.getKey();
                            FirebaseDatabase.getInstance().getReference("users")
                                    .child(uid).child("displayName").get()
                                    .addOnSuccessListener(nameSnap -> {
                                        String name = nameSnap.getValue(String.class);
                                        memberNames.put(uid, name != null ? name : uid);
                                    });
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void loadTransactions() {
        FirebaseDatabase.getInstance().getReference("ledger").child(groupId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        transactions.clear();
                        double total = 0, myContrib = 0;
                        for (DataSnapshot snap : snapshot.getChildren()) {
                            Transaction tx = snap.getValue(Transaction.class);
                            if (tx == null) continue;
                            tx.transactionId = snap.getKey();
                            transactions.add(tx);
                            if (!tx.settled) {
                                total += tx.amount;
                                if (myUid.equals(tx.payerId)) myContrib += tx.amount;
                            }
                        }
                        adapter.notifyDataSetChanged();
                        tvTotal.setText(String.format("總支出：$%.0f", total));
                        tvMyContrib.setText(String.format("我的貢獻：+$%.0f", myContrib));
                        calculateDebt(transactions);
                    }
                    @Override public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void calculateDebt(List<Transaction> txs) {
        Map<String, Double> balance = new HashMap<>();
        for (Transaction tx : txs) {
            if (tx.settled) continue; // 已結算不計入欠款
            if (tx.memberAmounts != null && !tx.memberAmounts.isEmpty()) {
                // 自訂個人金額模式
                balance.merge(tx.payerId, tx.amount, Double::sum);
                for (Map.Entry<String, Double> entry : tx.memberAmounts.entrySet()) {
                    balance.merge(entry.getKey(), -entry.getValue(), Double::sum);
                }
            } else if (tx.splitCount > 0) {
                // 平均分攤模式（舊資料相容）
                double share = tx.amount / tx.splitCount;
                balance.merge(tx.payerId, tx.amount, Double::sum);
                if (tx.splitMemberIds != null) {
                    for (String uid : tx.splitMemberIds) {
                        balance.merge(uid, -share, Double::sum);
                    }
                }
            }
        }
        double myBalance = balance.getOrDefault(myUid, 0.0);
        if (myBalance > 0) {
            tvDebt.setText(String.format("你應收回：$%.0f", myBalance));
        } else if (myBalance < 0) {
            tvDebt.setText(String.format("你尚欠：$%.0f", -myBalance));
        } else {
            tvDebt.setText("帳目已平衡");
        }
    }

    private void showAddDialog() {
        if (memberNames.isEmpty()) {
            Toast.makeText(this, "成員資料尚未載入，請稍候再試", Toast.LENGTH_SHORT).show();
            return;
        }

        // Build dialog view programmatically
        ScrollView scrollView = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int p16 = dp(16), p8 = dp(8), p4 = dp(4);
        container.setPadding(p16, p8, p16, p8);

        // Title input
        EditText etTitle = new EditText(this);
        etTitle.setHint("項目名稱（必填）");
        container.addView(etTitle);

        // Payer info
        TextView tvPayer = new TextView(this);
        tvPayer.setText("付款人：" + memberNames.getOrDefault(myUid, "我"));
        tvPayer.setTextSize(13);
        tvPayer.setTextColor(0xFF757575);
        LinearLayout.LayoutParams payerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        payerParams.topMargin = p8;
        tvPayer.setLayoutParams(payerParams);
        container.addView(tvPayer);

        // Section header
        TextView tvHeader = new TextView(this);
        tvHeader.setText("各人分攤金額（元）：");
        tvHeader.setTextSize(13);
        tvHeader.setTextColor(0xFF212121);
        tvHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        headerParams.topMargin = dp(12);
        headerParams.bottomMargin = p4;
        tvHeader.setLayoutParams(headerParams);
        container.addView(tvHeader);

        // Member rows: CheckBox + amount EditText
        Map<String, CheckBox> checkBoxMap = new LinkedHashMap<>();
        Map<String, EditText> amountMap = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : memberNames.entrySet()) {
            String uid = entry.getKey();
            String name = entry.getValue();

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.topMargin = p4;
            row.setLayoutParams(rowParams);

            CheckBox cb = new CheckBox(this);
            cb.setText(uid.equals(myUid) ? name + "（我）" : name);
            cb.setChecked(true);
            LinearLayout.LayoutParams cbParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cb.setLayoutParams(cbParams);
            row.addView(cb);

            EditText etAmt = new EditText(this);
            etAmt.setHint("0");
            etAmt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            LinearLayout.LayoutParams amtParams = new LinearLayout.LayoutParams(dp(80), LinearLayout.LayoutParams.WRAP_CONTENT);
            etAmt.setLayoutParams(amtParams);
            row.addView(etAmt);

            cb.setOnCheckedChangeListener((btn, isChecked) -> {
                etAmt.setEnabled(isChecked);
                etAmt.setAlpha(isChecked ? 1f : 0.35f);
            });

            container.addView(row);
            checkBoxMap.put(uid, cb);
            amountMap.put(uid, etAmt);
        }

        scrollView.addView(container);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("新增支出")
                .setView(scrollView)
                .setPositiveButton("新增", null)
                .setNegativeButton("取消", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String title = etTitle.getText().toString().trim();
                    if (TextUtils.isEmpty(title)) {
                        Toast.makeText(this, "請填寫項目名稱", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Map<String, Double> memberAmounts = new HashMap<>();
                    double total = 0;
                    for (Map.Entry<String, CheckBox> cbEntry : checkBoxMap.entrySet()) {
                        if (!cbEntry.getValue().isChecked()) continue;
                        String uid = cbEntry.getKey();
                        EditText et = amountMap.get(uid);
                        String s = et != null ? et.getText().toString().trim() : "";
                        if (TextUtils.isEmpty(s)) continue;
                        double amt = Double.parseDouble(s);
                        if (amt > 0) {
                            memberAmounts.put(uid, amt);
                            total += amt;
                        }
                    }

                    if (total <= 0) {
                        Toast.makeText(this, "請至少填入一筆金額", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    List<String> splitIds = new ArrayList<>(memberAmounts.keySet());
                    String myName = memberNames.getOrDefault(myUid, "我");
                    Transaction tx = new Transaction(title, total, myUid, myName, splitIds, "其他");
                    tx.memberAmounts = memberAmounts;

                    FirebaseDatabase.getInstance().getReference("ledger")
                            .child(groupId).push().setValue(tx);
                    dialog.dismiss();
                }));

        dialog.show();
    }

    private void showTransactionDetail(Transaction tx) {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(16), dp(8), dp(16), dp(8));

        // Payer row
        addDetailRow(container, "付款人", tx.payerName + "（$" + (int) tx.amount + " 元）");

        // Per-member breakdown header
        TextView tvMemberHeader = new TextView(this);
        tvMemberHeader.setText("各人分攤：");
        tvMemberHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        tvMemberHeader.setTextSize(13);
        tvMemberHeader.setTextColor(0xFF212121);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(12);
        hp.bottomMargin = dp(4);
        tvMemberHeader.setLayoutParams(hp);
        container.addView(tvMemberHeader);

        if (tx.memberAmounts != null && !tx.memberAmounts.isEmpty()) {
            for (Map.Entry<String, Double> entry : tx.memberAmounts.entrySet()) {
                String name = memberNames.getOrDefault(entry.getKey(), entry.getKey());
                boolean isPayer = entry.getKey().equals(tx.payerId);
                String label = name + (isPayer ? "（付款人）" : "");
                addDetailRow(container, label, "$" + (int) Math.round(entry.getValue()) + " 元");
            }
        } else if (tx.splitCount > 0 && tx.splitMemberIds != null) {
            double share = tx.amount / tx.splitCount;
            for (String uid : tx.splitMemberIds) {
                String name = memberNames.getOrDefault(uid, uid);
                addDetailRow(container, name, "$" + (int) Math.round(share) + " 元");
            }
        } else {
            addDetailRow(container, "（無分攤資料）", "");
        }

        scrollView.addView(container);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(tx.title + (tx.settled ? "（已結算）" : ""))
                .setView(scrollView)
                .setNegativeButton("關閉", null);

        // Settle button: only for payer, only if not yet settled
        if (!tx.settled && myUid != null && myUid.equals(tx.payerId)
                && tx.transactionId != null) {
            builder.setPositiveButton("結算此筆", (dialog, which) -> settleTransaction(tx));
        }

        builder.show();
    }

    private void addDetailRow(LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(3);
        row.setLayoutParams(rp);

        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextSize(13);
        tvLabel.setTextColor(0xFF555555);
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvLabel);

        TextView tvValue = new TextView(this);
        tvValue.setText(value);
        tvValue.setTextSize(13);
        tvValue.setTextColor(0xFF212121);
        tvValue.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(tvValue);

        parent.addView(row);
    }

    private void settleTransaction(Transaction tx) {
        FirebaseDatabase.getInstance().getReference("ledger")
                .child(groupId).child(tx.transactionId).child("settled").setValue(true)
                .addOnSuccessListener(v ->
                        Toast.makeText(this, "已結算：" + tx.title, Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "結算失敗", Toast.LENGTH_SHORT).show());
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
