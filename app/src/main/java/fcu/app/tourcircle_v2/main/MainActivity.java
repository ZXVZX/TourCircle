package fcu.app.tourcircle_v2.main;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.main.chat.ChatFragment;
import fcu.app.tourcircle_v2.main.map.MapFragment;
import fcu.app.tourcircle_v2.main.profile.ProfileFragment;
import fcu.app.tourcircle_v2.main.tasks.TasksFragment;

public class MainActivity extends AppCompatActivity {

    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bottomNav = findViewById(R.id.bottom_nav);
        if (savedInstanceState == null) {
            loadFragment(new MapFragment());
        }

        bottomNav.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();
            if (id == R.id.nav_map) fragment = new MapFragment();
            else if (id == R.id.nav_chat) fragment = new ChatFragment();
            else if (id == R.id.nav_tasks) fragment = new TasksFragment();
            else fragment = new ProfileFragment();
            loadFragment(fragment);
            return true;
        });

        // Handle navigate_to_map from GroupMembersActivity
        if (getIntent().getBooleanExtra("navigate_to_map", false)) {
            bottomNav.setSelectedItemId(R.id.nav_map);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent.getBooleanExtra("navigate_to_map", false)) {
            bottomNav.setSelectedItemId(R.id.nav_map);
        }
    }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }
}
