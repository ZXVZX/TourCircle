package fcu.app.tourcircle_v2.main;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.auth.LoginActivity;
import fcu.app.tourcircle_v2.model.Group;
import fcu.app.tourcircle_v2.main.profile.CreateGroupActivity;
import fcu.app.tourcircle_v2.main.profile.JoinGroupActivity;

public class GroupSelectActivity extends AppCompatActivity {

    private LinearLayout groupContainer;
    private TextView tvUserName;
    private ProgressBar progressBar;
    private String uid;

    private Query groupsQuery;
    private ValueEventListener groupsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_select);

        groupContainer = findViewById(R.id.group_container);
        tvUserName = findViewById(R.id.tv_user_name);
        progressBar = findViewById(R.id.progress_bar);

        findViewById(R.id.btn_create_group).setOnClickListener(v ->
                startActivity(new Intent(this, CreateGroupActivity.class)));
        findViewById(R.id.btn_join_group).setOnClickListener(v ->
                startActivity(new Intent(this, JoinGroupActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Get uid fresh each time (handles post-login and auth state restoration)
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        uid = user.getUid();
        loadUserName();
        attachGroupsListener();
    }

    @Override
    protected void onStop() {
        super.onStop();
        detachGroupsListener();
    }

    private void loadUserName() {
        SharedPreferences prefs = getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
        String saved = prefs.getString("my_display_name", null);
        if (saved != null) tvUserName.setText(saved);

        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .child("displayName").get()
                .addOnSuccessListener(snap -> {
                    String name = snap.getValue(String.class);
                    if (name != null) {
                        tvUserName.setText(name);
                        prefs.edit().putString("my_display_name", name).apply();
                    }
                });
    }

    private void attachGroupsListener() {
        detachGroupsListener(); // remove any previous listener first

        progressBar.setVisibility(View.VISIBLE);
        groupContainer.removeAllViews();

        groupsQuery = FirebaseDatabase.getInstance().getReference("groups")
                .orderByChild("members/" + uid).equalTo(true);

        groupsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                groupContainer.removeAllViews();
                if (!snapshot.hasChildren()) {
                    showEmptyState();
                    return;
                }
                for (DataSnapshot snap : snapshot.getChildren()) {
                    Group group = snap.getValue(Group.class);
                    if (group != null) {
                        group.groupId = snap.getKey();
                        addGroupCard(group);
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                progressBar.setVisibility(View.GONE);
                Toast.makeText(GroupSelectActivity.this,
                        "載入群組失敗：" + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        };

        groupsQuery.addValueEventListener(groupsListener);
    }

    private void detachGroupsListener() {
        if (groupsQuery != null && groupsListener != null) {
            groupsQuery.removeEventListener(groupsListener);
            groupsQuery = null;
            groupsListener = null;
        }
    }

    private void addGroupCard(Group group) {
        int dp8 = dp(8);
        int dp16 = dp(16);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(0xFFFFFFFF);
        card.setPadding(dp16, dp16, dp16, dp16);
        card.setElevation(dp(2));
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp16, dp8, dp16, 0);
        card.setLayoutParams(params);

        TextView tvName = new TextView(this);
        tvName.setText(group.name);
        tvName.setTextSize(16);
        tvName.setTextColor(0xFF212121);
        tvName.setTypeface(null, Typeface.BOLD);
        card.addView(tvName);

        int memberCount = (group.members != null) ? group.members.size() : 1;
        TextView tvInfo = new TextView(this);
        tvInfo.setText("邀請碼：" + (group.code != null ? group.code : "—")
                + "　成員：" + memberCount + " 人");
        tvInfo.setTextSize(13);
        tvInfo.setTextColor(0xFF757575);
        tvInfo.setPadding(0, dp(4), 0, 0);
        card.addView(tvInfo);

        TextView tvHint = new TextView(this);
        tvHint.setText("點擊進入 ›");
        tvHint.setTextSize(12);
        tvHint.setTextColor(getResources().getColor(R.color.green_primary, null));
        tvHint.setPadding(0, dp(6), 0, 0);
        card.addView(tvHint);

        card.setOnClickListener(v -> enterGroup(group));
        groupContainer.addView(card);
    }

    private void showEmptyState() {
        TextView tv = new TextView(this);
        tv.setText("尚未加入任何群組\n請建立或加入一個群組");
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(15);
        tv.setTextColor(0xFF9E9E9E);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(48);
        tv.setLayoutParams(params);
        groupContainer.addView(tv);
    }

    private void enterGroup(Group group) {
        getSharedPreferences("tc_prefs", Context.MODE_PRIVATE).edit()
                .putString("current_group_id", group.groupId)
                .putString("current_group_name", group.name != null ? group.name : "")
                .putString("current_group_code", group.code != null ? group.code : "")
                .apply();
        startActivity(new Intent(this, MainActivity.class));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
