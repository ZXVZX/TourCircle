package fcu.app.tourcircle_v2.main.tasks;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.ItineraryItem;

public class TasksFragment extends Fragment {

    private TextView tvProgress, tvGroupName;
    private ProgressBar progressBar;
    private RecyclerView recyclerTasks;
    private Button btnItinerary, btnLedger;
    private ItineraryAdapter adapter;
    private List<ItineraryItem> items = new ArrayList<>();
    private String groupId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tasks, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
        groupId = prefs.getString("current_group_id", null);
        String groupName = prefs.getString("current_group_name", "我的行程");

        tvProgress = view.findViewById(R.id.tv_progress);
        tvGroupName = view.findViewById(R.id.tv_group_name);
        progressBar = view.findViewById(R.id.progress_bar);
        recyclerTasks = view.findViewById(R.id.recycler_tasks);
        btnItinerary = view.findViewById(R.id.btn_itinerary);
        btnLedger = view.findViewById(R.id.btn_ledger);

        tvGroupName.setText(groupName);

        adapter = new ItineraryAdapter(items, groupId);
        recyclerTasks.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerTasks.setAdapter(adapter);

        btnItinerary.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ItineraryActivity.class);
            intent.putExtra("groupId", groupId);
            startActivity(intent);
        });
        btnLedger.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), LedgerActivity.class);
            intent.putExtra("groupId", groupId);
            startActivity(intent);
        });

        if (groupId != null) loadTasks();
    }

    private void loadTasks() {
        FirebaseDatabase.getInstance().getReference("itinerary").child(groupId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded()) return;
                        items.clear();
                        for (DataSnapshot snap : snapshot.getChildren()) {
                            ItineraryItem item = snap.getValue(ItineraryItem.class);
                            if (item != null) {
                                item.itemId = snap.getKey();
                                items.add(item);
                            }
                        }
                        adapter.notifyDataSetChanged();
                        updateProgress();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void updateProgress() {
        if (items.isEmpty()) {
            tvProgress.setText("當前進度：0%");
            progressBar.setProgress(0);
            return;
        }
        long completed = items.stream().filter(i -> i.completed).count();
        int pct = (int) (completed * 100 / items.size());
        tvProgress.setText("當前進度：" + pct + "%");
        progressBar.setProgress(pct);
    }
}
