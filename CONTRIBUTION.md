# 成員 B 負責模組

**負責人**：Wilson

## 實作內容

### 群組管理
- `main/GroupSelectActivity.java` — 群組選擇頁
- `main/profile/CreateGroupActivity.java` — 建立群組
- `main/profile/JoinGroupActivity.java` — 加入群組（代碼 / QR 掃碼）
- `main/profile/GroupMembersActivity.java` — 群組成員清單
- `main/profile/MembersAdapter.java`、`MemberProfileActivity.java`
- `model/Group.java`

### 地圖與位置
- `main/map/MapFragment.java` — 即時地圖（成員 marker、集合點、SOS、天氣）
- `main/map/GeofenceActivity.java` — 電子圍欄設定（組長專用）
- `service/LocationService.java` — 背景定位 Foreground Service

### 相關資源
- `res/layout/fragment_map.xml`、`activity_geofence.xml`
- `res/layout/activity_group_select.xml`、`activity_group_members.xml` 等
- `res/drawable/ic_locate.xml`、`ic_geofence.xml`
