package fcu.app.tourcircle_v2.main.profile;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

import fcu.app.tourcircle_v2.R;

public class EditProfileActivity extends AppCompatActivity {

    private EditText etPhone, etBio;
    private Button btnSave;
    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        uid = FirebaseAuth.getInstance().getUid();
        etPhone = findViewById(R.id.et_phone);
        etBio = findViewById(R.id.et_bio);
        btnSave = findViewById(R.id.btn_save);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        loadCurrentData();
        btnSave.setOnClickListener(v -> saveProfile());
    }

    private void loadCurrentData() {
        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        etPhone.setText(snapshot.child("phone").getValue(String.class));
                        etBio.setText(snapshot.child("bio").getValue(String.class));
                    }
                    @Override
                    public void onCancelled(DatabaseError error) {}
                });
    }

    private void saveProfile() {
        Map<String, Object> updates = new HashMap<>();
        updates.put("phone", etPhone.getText().toString().trim());
        updates.put("bio", etBio.getText().toString().trim());

        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .updateChildren(updates)
                .addOnSuccessListener(v -> {
                    Toast.makeText(this, "儲存成功", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "儲存失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show());
    }
}
