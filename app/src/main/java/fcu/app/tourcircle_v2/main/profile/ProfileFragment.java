package fcu.app.tourcircle_v2.main.profile;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.auth.LoginActivity;
import fcu.app.tourcircle_v2.main.GroupSelectActivity;

public class ProfileFragment extends Fragment {

    private TextView tvName, tvPhone, tvBio, tvGroupCode;
    private Button btnEditProfile, btnLogout, btnViewMembers, btnSwitchGroup;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvName = view.findViewById(R.id.tv_name);
        tvPhone = view.findViewById(R.id.tv_phone);
        tvBio = view.findViewById(R.id.tv_bio);
        tvGroupCode = view.findViewById(R.id.tv_group_code);
        btnEditProfile = view.findViewById(R.id.btn_edit_profile);
        btnLogout = view.findViewById(R.id.btn_logout);
        btnViewMembers = view.findViewById(R.id.btn_view_members);
        btnSwitchGroup = view.findViewById(R.id.btn_switch_group);

        loadUserInfo();

        btnEditProfile.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));

        btnViewMembers.setOnClickListener(v -> {
            SharedPreferences prefs = requireActivity()
                    .getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
            String groupId = prefs.getString("current_group_id", null);
            if (groupId == null) return;
            Intent intent = new Intent(requireContext(), GroupMembersActivity.class);
            intent.putExtra("groupId", groupId);
            startActivity(intent);
        });

        btnSwitchGroup.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), GroupSelectActivity.class)));

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            requireActivity().getSharedPreferences("tc_prefs", Context.MODE_PRIVATE)
                    .edit().clear().apply();
            startActivity(new Intent(requireContext(), LoginActivity.class));
            requireActivity().finish();
        });
    }

    private void loadUserInfo() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded()) return;
                        String name = snapshot.child("displayName").getValue(String.class);
                        String phone = snapshot.child("phone").getValue(String.class);
                        String bio = snapshot.child("bio").getValue(String.class);

                        tvName.setText(name != null ? name : "");
                        tvPhone.setText(phone != null && !phone.isEmpty() ? phone : "尚未填寫");
                        tvBio.setText(bio != null && !bio.isEmpty() ? bio : "尚未填寫");
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });

        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
        String groupCode = prefs.getString("current_group_code", null);
        String groupName = prefs.getString("current_group_name", null);
        if (groupCode != null) {
            tvGroupCode.setText("群組：" + groupName + "　代碼：" + groupCode);
        } else {
            tvGroupCode.setText("尚未加入群組");
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadUserInfo();
    }
}
