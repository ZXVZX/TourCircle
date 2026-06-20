# 成員 A 負責模組

**負責人**：ZXVZX

## 實作內容

### 身份驗證
- `auth/LoginActivity.java` — 登入（Email/密碼、記住我、忘記密碼）
- `auth/RegisterActivity.java` — 註冊（顯示名稱、Email、密碼、同意條款）

### 主介面框架
- `TourCircleApp.java` — Application 類別（Firebase 持久化）
- `main/MainActivity.java` — BottomNavigationView 主框架

### 個人資料
- `main/profile/ProfileFragment.java` — 個人資料頁
- `main/profile/EditProfileActivity.java` — 編輯電話、自我介紹

### 資料模型
- `model/User.java`

### 共用設定
- `AndroidManifest.xml`、`app/build.gradle`、`google-services.json`
- `res/values/colors.xml`、`strings.xml`、`themes.xml`
