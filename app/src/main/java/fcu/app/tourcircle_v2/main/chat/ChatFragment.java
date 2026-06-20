package fcu.app.tourcircle_v2.main.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.ArrayList;
import java.util.List;

import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.Message;

public class ChatFragment extends Fragment {

    private RecyclerView recyclerView;
    private EditText etInput;
    private ImageButton btnSend;
    private ChatAdapter adapter;
    private final List<Message> messages = new ArrayList<>();

    private String groupId;
    private String myUid;
    private String myName;
    private DatabaseReference messagesRef;
    private ChildEventListener childEventListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SharedPreferences prefs = requireActivity().getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
        groupId = prefs.getString("current_group_id", null);
        String groupName = prefs.getString("current_group_name", "群組聊天");
        myUid = FirebaseAuth.getInstance().getUid();
        myName = prefs.getString("my_display_name", "");

        ((TextView) view.findViewById(R.id.tv_group_name)).setText(groupName);

        recyclerView = view.findViewById(R.id.recycler_chat);
        etInput = view.findViewById(R.id.et_input);
        btnSend = view.findViewById(R.id.btn_send);

        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        layoutManager.setStackFromEnd(true);
        recyclerView.setLayoutManager(layoutManager);
        adapter = new ChatAdapter(messages, myUid);
        recyclerView.setAdapter(adapter);

        btnSend.setOnClickListener(v -> sendMessage());

        if (groupId != null) {
            if (myName.isEmpty()) {
                loadMyName();
            } else {
                startListening();
            }
        }
    }

    private void loadMyName() {
        if (myUid == null) return;
        FirebaseDatabase.getInstance().getReference("users").child(myUid)
                .child("displayName").get()
                .addOnSuccessListener(snap -> {
                    String name = snap.getValue(String.class);
                    myName = (name != null && !name.isEmpty()) ? name : "用戶";
                    requireActivity().getSharedPreferences("tc_prefs", Context.MODE_PRIVATE)
                            .edit().putString("my_display_name", myName).apply();
                    startListening();
                })
                .addOnFailureListener(e -> {
                    myName = "用戶";
                    startListening();
                });
    }

    private void startListening() {
        if (groupId == null) return;
        messages.clear();
        if (adapter != null) adapter.notifyDataSetChanged();

        messagesRef = FirebaseDatabase.getInstance().getReference("messages").child(groupId);
        childEventListener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot snapshot, @Nullable String prev) {
                Message msg = snapshot.getValue(Message.class);
                if (msg == null) return;
                msg.messageId = snapshot.getKey();
                messages.add(msg);
                adapter.notifyItemInserted(messages.size() - 1);
                recyclerView.scrollToPosition(messages.size() - 1);
            }
            @Override public void onChildChanged(@NonNull DataSnapshot s, @Nullable String p) {}
            @Override public void onChildRemoved(@NonNull DataSnapshot s) {}
            @Override public void onChildMoved(@NonNull DataSnapshot s, @Nullable String p) {}
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };
        messagesRef.limitToLast(100).addChildEventListener(childEventListener);
    }

    private void sendMessage() {
        if (messagesRef == null) return;
        String text = etInput.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;
        Message msg = new Message(myUid, myName, text, System.currentTimeMillis());
        messagesRef.push().setValue(msg);
        etInput.setText("");
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (messagesRef != null && childEventListener != null) {
            messagesRef.removeEventListener(childEventListener);
        }
    }
}
