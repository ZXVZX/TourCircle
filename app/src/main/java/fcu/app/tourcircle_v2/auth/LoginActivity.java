package fcu.app.tourcircle_v2.auth;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.main.GroupSelectActivity;

public class LoginActivity extends AppCompatActivity {

    private EditText etAccount, etPassword;
    private Button btnLogin;
    private TextView tvRegister, tvForgot;
    private ProgressBar progressBar;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        FirebaseUser current = mAuth.getCurrentUser();
        SharedPreferences prefs = getSharedPreferences("tc_prefs", MODE_PRIVATE);
        if (current != null && prefs.getBoolean("stay_logged_in", false)) {
            goToGroupSelect();
            return;
        }

        setContentView(R.layout.activity_login);

        etAccount = findViewById(R.id.et_account);
        etPassword = findViewById(R.id.et_password);
        btnLogin = findViewById(R.id.btn_login);
        tvRegister = findViewById(R.id.tv_register);
        tvForgot = findViewById(R.id.tv_forgot);
        progressBar = findViewById(R.id.progress_bar);

        btnLogin.setOnClickListener(v -> doLogin());
        tvRegister.setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
        tvForgot.setOnClickListener(v -> doForgotPassword());
    }

    private void doLogin() {
        String account = etAccount.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(account) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "請填寫帳號與密碼", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        mAuth.signInWithEmailAndPassword(account, password)
                .addOnSuccessListener(result -> {
                    String uid = result.getUser().getUid();
                    SharedPreferences prefs = getSharedPreferences("tc_prefs", MODE_PRIVATE);
                    prefs.edit().putBoolean("stay_logged_in", true).apply();
                    setLoading(false);
                    // fetch & save displayName so chat never shows "我"
                    FirebaseDatabase.getInstance().getReference("users").child(uid)
                            .child("displayName").get()
                            .addOnSuccessListener(snap -> {
                                String name = snap.getValue(String.class);
                                if (name != null) {
                                    prefs.edit().putString("my_display_name", name).apply();
                                }
                            });
                    goToGroupSelect();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "登入失敗：" + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void doForgotPassword() {
        String account = etAccount.getText().toString().trim();
        if (TextUtils.isEmpty(account)) {
            Toast.makeText(this, "請先填寫帳號（Email）", Toast.LENGTH_SHORT).show();
            return;
        }
        mAuth.sendPasswordResetEmail(account)
                .addOnSuccessListener(v -> Toast.makeText(this, "重設密碼信已寄出", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "寄送失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void goToGroupSelect() {
        startActivity(new Intent(this, GroupSelectActivity.class));
        finish();
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
    }
}
