package fcu.app.tourcircle_v2.main.tasks;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.ItineraryItem;

public class ItineraryActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ItineraryAdapter adapter;
    private final List<ItineraryItem> displayItems = new ArrayList<>();
    private final List<ItineraryItem> allItems = new ArrayList<>();
    private String groupId;
    private boolean showCompleted = false;

    private TextView tabToday, tabDone;
    private View indicatorToday, indicatorDone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_itinerary);

        groupId = getIntent().getStringExtra("groupId");
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        // Date header
        TextView tvDate = findViewById(R.id.tv_date);
        String date = new SimpleDateFormat("今日（M月d日）", Locale.CHINESE).format(new Date());
        tvDate.setText(date);

        // Tabs
        tabToday = findViewById(R.id.tab_today);
        tabDone = findViewById(R.id.tab_done);
        indicatorToday = findViewById(R.id.indicator_today);
        indicatorDone = findViewById(R.id.indicator_done);
        tabToday.setOnClickListener(v -> selectTab(false));
        tabDone.setOnClickListener(v -> selectTab(true));
        selectTab(false);

        recyclerView = findViewById(R.id.recycler_itinerary);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ItineraryAdapter(displayItems, groupId);
        recyclerView.setAdapter(adapter);

        FloatingActionButton fab = findViewById(R.id.fab_add);
        fab.setOnClickListener(v -> showAddDialog());

        loadItinerary();
    }

    private void selectTab(boolean completed) {
        showCompleted = completed;
        int green = getResources().getColor(R.color.green_primary, null);
        int gray = getResources().getColor(R.color.gray_medium, null);
        int white = getResources().getColor(android.R.color.white, null);

        tabToday.setTextColor(completed ? gray : green);
        tabToday.setTypeface(null, completed ? Typeface.NORMAL : Typeface.BOLD);
        tabDone.setTextColor(completed ? green : gray);
        tabDone.setTypeface(null, completed ? Typeface.BOLD : Typeface.NORMAL);

        if (indicatorToday != null) indicatorToday.setBackgroundColor(completed ? white : green);
        if (indicatorDone != null) indicatorDone.setBackgroundColor(completed ? green : white);

        filterItems();
    }

    private void filterItems() {
        displayItems.clear();
        for (ItineraryItem item : allItems) {
            if (item.completed == showCompleted) displayItems.add(item);
        }
        if (!showCompleted) {
            displayItems.sort((a, b) -> {
                if (a.time == null || a.time.isEmpty()) return 1;
                if (b.time == null || b.time.isEmpty()) return -1;
                return a.time.compareTo(b.time);
            });
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void loadItinerary() {
        FirebaseDatabase.getInstance().getReference("itinerary").child(groupId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        allItems.clear();
                        for (DataSnapshot snap : snapshot.getChildren()) {
                            ItineraryItem item = snap.getValue(ItineraryItem.class);
                            if (item != null) {
                                item.itemId = snap.getKey();
                                allItems.add(item);
                            }
                        }
                        filterItems();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void showAddDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_itinerary, null);
        EditText etTitle = dialogView.findViewById(R.id.et_title);
        EditText etTime = dialogView.findViewById(R.id.et_time);
        EditText etDesc = dialogView.findViewById(R.id.et_desc);
        EditText etLocation = dialogView.findViewById(R.id.et_location);

        etTime.setFocusable(false);
        etTime.setClickable(true);
        etTime.setHint("點擊選擇時間");
        final int[] hour = {Calendar.getInstance().get(Calendar.HOUR_OF_DAY)};
        final int[] minute = {Calendar.getInstance().get(Calendar.MINUTE)};
        etTime.setOnClickListener(v ->
                new TimePickerDialog(this, (tp, h, m) -> {
                    hour[0] = h;
                    minute[0] = m;
                    etTime.setText(String.format(Locale.getDefault(), "%02d:%02d", h, m));
                }, hour[0], minute[0], true).show());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("新增行程")
                .setView(dialogView)
                .setPositiveButton("新增", null)
                .setNegativeButton("取消", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                String title = etTitle.getText().toString().trim();
                if (TextUtils.isEmpty(title)) {
                    Toast.makeText(this, "請輸入標題", Toast.LENGTH_SHORT).show();
                    return;
                }
                String time = etTime.getText().toString().trim();
                if (time.isEmpty()) {
                    time = String.format(Locale.getDefault(), "%02d:%02d", hour[0], minute[0]);
                }
                ItineraryItem item = new ItineraryItem(
                        title,
                        etDesc.getText().toString().trim(),
                        time,
                        etLocation.getText().toString().trim(),
                        allItems.size()
                );
                FirebaseDatabase.getInstance().getReference("itinerary")
                        .child(groupId).push().setValue(item);
                dialog.dismiss();
            });
        });
        dialog.show();
    }
}
