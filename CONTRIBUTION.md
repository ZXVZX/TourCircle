# 成員 C 負責模組

**負責人**：knightchang

## 實作內容

### 聊天
- `main/chat/ChatFragment.java` — 群組聊天（Chat Tab）
- `main/chat/ChatRoomActivity.java` — 私訊聊天室（DM）
- `main/chat/ChatAdapter.java` — 訊息列表 Adapter（含頭像）
- `model/Message.java`

### 行程安排
- `main/tasks/TasksFragment.java` — Tasks Tab 入口
- `main/tasks/ItineraryActivity.java` — 行程時間軸
- `main/tasks/ItineraryAdapter.java`
- `model/ItineraryItem.java`

### 共同帳本
- `main/tasks/LedgerActivity.java` — 帳本（自訂分攤 / 詳情 / 結算）
- `main/tasks/LedgerAdapter.java` — 交易列表 Adapter
- `model/Transaction.java`

### 相關資源
- `res/layout/fragment_chat.xml`、`item_message_sent/received.xml`
- `res/layout/activity_itinerary.xml`、`activity_ledger.xml` 等
- `res/drawable/bg_bubble_*.xml`、`bg_dot_*.xml`
