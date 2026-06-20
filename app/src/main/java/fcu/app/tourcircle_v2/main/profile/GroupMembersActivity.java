package fcu.app.tourcircle_v2.main.profile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.ArrayList;
import java.util.List;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.main.MainActivity;
import fcu.app.tourcircle_v2.main.chat.ChatRoomActivity;
import fcu.app.tourcircle_v2.model.User;

public class GroupMembersActivity extends AppCompatActivity {

    private TextView tvGroupName, tvGroupCode;
    private ImageView ivQrCode;
    private RecyclerView recyclerMembers;
    private MembersAdapter adapter;
    private final List<User> members = new ArrayList<>();
    private String groupId;
    private String currentGroupName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_members);

        groupId = getIntent().getStringExtra("groupId");
        tvGroupName = findViewById(R.id.tv_group_name);
        tvGroupCode = findViewById(R.id.tv_group_code);
        ivQrCode = findViewById(R.id.iv_qr_code);
        recyclerMembers = findViewById(R.id.recycler_members);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        ImageButton btnCopy = findViewById(R.id.btn_copy_code);
        btnCopy.setOnClickListener(v -> {
            String code = tvGroupCode.getText().toString();
            if (!code.isEmpty()) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("group_code", code));
                Toast.makeText(this, "已複製代碼：" + code, Toast.LENGTH_SHORT).show();
            }
        });

        String myUid = FirebaseAuth.getInstance().getUid();

        adapter = new MembersAdapter(members, myUid,
                user -> {
                    Intent intent = new Intent(this, MemberProfileActivity.class);
                    intent.putExtra("uid", user.uid);
                    startActivity(intent);
                },
                user -> {
                    String uid1 = myUid != null ? myUid : "";
                    String uid2 = user.uid != null ? user.uid : "";
                    String dmId = uid1.compareTo(uid2) < 0
                            ? uid1 + "_" + uid2 : uid2 + "_" + uid1;
                    String dmName = "與 " + (user.displayName != null ? user.displayName : "對方") + " 的私訊";
                    Intent intent = new Intent(this, ChatRoomActivity.class);
                    intent.putExtra("groupId", dmId);
                    intent.putExtra("groupName", dmName);
                    startActivity(intent);
                },
                user -> {
                    // Save locate target, navigate to MainActivity map tab
                    getSharedPreferences("tc_prefs", android.content.Context.MODE_PRIVATE)
                            .edit().putString("locate_uid", user.uid).apply();
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    intent.putExtra("navigate_to_map", true);
                    startActivity(intent);
                });

        recyclerMembers.setLayoutManager(new LinearLayoutManager(this));
        recyclerMembers.setAdapter(adapter);

        loadGroupInfo();
    }

    private void loadGroupInfo() {
        FirebaseDatabase.getInstance().getReference("groups").child(groupId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String name = snapshot.child("name").getValue(String.class);
                        String code = snapshot.child("code").getValue(String.class);
                        String leaderId = snapshot.child("leaderId").getValue(String.class);

                        currentGroupName = name != null ? name : "";
                        tvGroupName.setText(currentGroupName);
                        tvGroupCode.setText(code);
                        generateQrCode(code);

                        members.clear();
                        for (DataSnapshot memberSnap : snapshot.child("members").getChildren()) {
                            String uid = memberSnap.getKey();
                            loadMemberInfo(uid, leaderId);
                        }
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void loadMemberInfo(String uid, String leaderId) {
        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        User user = snapshot.getValue(User.class);
                        if (user == null) return;
                        user.uid = uid;
                        if (uid.equals(leaderId)) {
                            members.add(0, user);
                        } else {
                            members.add(user);
                        }
                        adapter.notifyDataSetChanged();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void generateQrCode(String content) {
        if (content == null) return;
        QRCodeWriter writer = new QRCodeWriter();
        try {
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, 400, 400);
            int w = matrix.getWidth(), h = matrix.getHeight();
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            for (int x = 0; x < w; x++)
                for (int y = 0; y < h; y++)
                    bmp.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
            ivQrCode.setImageBitmap(bmp);
        } catch (WriterException e) {
            e.printStackTrace();
        }
    }
}
