package fcu.app.tourcircle_v2.main.profile;

import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import fcu.app.tourcircle_v2.R;

public class MemberProfileActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_member_profile);

        String uid = getIntent().getStringExtra("uid");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        if (uid != null) loadProfile(uid);
    }

    private void loadProfile(String uid) {
        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String name = snapshot.child("displayName").getValue(String.class);
                        String phone = snapshot.child("phone").getValue(String.class);
                        String bio = snapshot.child("bio").getValue(String.class);
                        Long lastUpdate = snapshot.child("lastLocationUpdate").getValue(Long.class);

                        ((TextView) findViewById(R.id.tv_name)).setText(name != null ? name : "未知");

                        String phoneText = (phone != null && !phone.isEmpty()) ? phone : "未填寫";
                        ((TextView) findViewById(R.id.tv_phone)).setText(phoneText);

                        String bioText = (bio != null && !bio.isEmpty()) ? bio : "未填寫";
                        ((TextView) findViewById(R.id.tv_bio)).setText(bioText);

                        TextView tvSeen = findViewById(R.id.tv_last_seen);
                        if (lastUpdate != null && lastUpdate > 0) {
                            long min = (System.currentTimeMillis() - lastUpdate) / 60000;
                            tvSeen.setText(min < 1 ? "位置剛剛更新" : min + " 分鐘前更新位置");
                        } else {
                            tvSeen.setText("未分享位置");
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }
}
