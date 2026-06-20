package fcu.app.tourcircle_v2.main.profile;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import androidx.activity.result.ActivityResultLauncher;

import fcu.app.tourcircle_v2.R;

public class JoinGroupActivity extends AppCompatActivity {

    private EditText etCode;
    private Button btnJoin, btnScan;
    private static final int CAMERA_PERM = 100;

    private final ActivityResultLauncher<ScanOptions> scanLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    etCode.setText(result.getContents());
                    joinByCode(result.getContents());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join_group);

        etCode = findViewById(R.id.et_code);
        btnJoin = findViewById(R.id.btn_join);
        btnScan = findViewById(R.id.btn_scan);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnJoin.setOnClickListener(v -> {
            String code = etCode.getText().toString().trim();
            if (TextUtils.isEmpty(code)) {
                Toast.makeText(this, "請輸入群組代碼", Toast.LENGTH_SHORT).show();
                return;
            }
            joinByCode(code);
        });

        btnScan.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.CAMERA}, CAMERA_PERM);
            } else {
                launchScanner();
            }
        });
    }

    private void launchScanner() {
        ScanOptions options = new ScanOptions();
        options.setPrompt("對準 QR Code");
        options.setBeepEnabled(true);
        options.setOrientationLocked(false);
        scanLauncher.launch(options);
    }

    private void joinByCode(String code) {
        Query query = FirebaseDatabase.getInstance().getReference("groups")
                .orderByChild("code").equalTo(code);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    Toast.makeText(JoinGroupActivity.this, "找不到此代碼的群組", Toast.LENGTH_SHORT).show();
                    return;
                }
                DataSnapshot groupSnap = snapshot.getChildren().iterator().next();
                String groupId = groupSnap.getKey();
                String groupName = groupSnap.child("name").getValue(String.class);
                String uid = FirebaseAuth.getInstance().getUid();

                FirebaseDatabase.getInstance().getReference("groups")
                        .child(groupId).child("members").child(uid).setValue(true)
                        .addOnSuccessListener(v -> {
                            FirebaseDatabase.getInstance().getReference("users")
                                    .child(uid).child("currentGroupId").setValue(groupId);

                            getSharedPreferences("tc_prefs", Context.MODE_PRIVATE).edit()
                                    .putString("current_group_id", groupId)
                                    .putString("current_group_name", groupName)
                                    .putString("current_group_code", code)
                                    .apply();

                            Toast.makeText(JoinGroupActivity.this,
                                    "成功加入：" + groupName, Toast.LENGTH_SHORT).show();
                            finish();
                        });
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERM && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            launchScanner();
        }
    }
}
