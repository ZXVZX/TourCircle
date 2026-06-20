package fcu.app.tourcircle_v2.model;

import java.util.List;
import java.util.Map;

public class Transaction {
    public String transactionId;
    public String title;
    public double amount;
    public String payerId;
    public String payerName;
    public List<String> splitMemberIds;
    public int splitCount;
    public long timestamp;
    public String category;
    public Map<String, Double> memberAmounts; // uid → 個人分攤金額
    public boolean settled = false;           // 是否已結算

    public Transaction() {}

    public Transaction(String title, double amount, String payerId, String payerName,
                       List<String> splitMemberIds, String category) {
        this.title = title;
        this.amount = amount;
        this.payerId = payerId;
        this.payerName = payerName;
        this.splitMemberIds = splitMemberIds;
        this.splitCount = splitMemberIds.size();
        this.timestamp = System.currentTimeMillis();
        this.category = category;
    }
}
