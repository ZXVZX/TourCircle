package fcu.app.tourcircle_v2.main.profile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;

import java.util.Random;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.Group;

public class CreateGroupActivity extends AppCompatActivity {

    private EditText etGroupName;
    private Spinner spinnerType;
    private Button btnCreate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        etGroupName = findViewById(R.id.et_group_name);
        spinnerType = findViewById(R.id.spinner_type);
        btnCreate = findViewById(R.id.btn_create);

        String[] types = {"旅遊導覽", "美食探店", "戶外活動", "其他"};
        spinnerType.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, types));

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnCreate.setOnClickListener(v -> createGroup());
    }

    private void createGroup() {
        String name = etGroupName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) {
            Toast.makeText(this, "請輸入群組名稱", Toast.LENGTH_SHORT).show();
            return;
        }

        String uid = FirebaseAuth.getInstance().getUid();
        String type = spinnerType.getSelectedItem().toString();
        String code = generateCode();
        String groupId = FirebaseDatabase.getInstance().getReference("groups").push().getKey();

        Group group = new Group(groupId, name, type, code, uid);
        group.members.put(uid, true);

        FirebaseDatabase.getInstance().getReference("groups").child(groupId)
                .setValue(group)
                .addOnSuccessListener(v -> {
                    FirebaseDatabase.getInstance().getReference("users")
                            .child(uid).child("currentGroupId").setValue(groupId);

                    getSharedPreferences("tc_prefs", Context.MODE_PRIVATE).edit()
                            .putString("current_group_id", groupId)
                            .putString("current_group_name", name)
                            .putString("current_group_code", code)
                            .apply();

                    Toast.makeText(this, "群組建立成功！代碼：" + code, Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "建立失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private String generateCode() {
        Random rand = new Random();
        return String.format("%06d", rand.nextInt(1000000));
    }
}
