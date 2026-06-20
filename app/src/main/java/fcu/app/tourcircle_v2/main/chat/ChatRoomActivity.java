package fcu.app.tourcircle_v2.main.chat;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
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

public class ChatRoomActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private EditText etInput;
    private ImageButton btnSend;
    private ChatAdapter adapter;
    private List<Message> messages = new ArrayList<>();

    private String groupId;
    private String myUid;
    private String myName;
    private DatabaseReference messagesRef;
    private ChildEventListener childEventListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat_room);

        groupId = getIntent().getStringExtra("groupId");
        String groupName = getIntent().getStringExtra("groupName");
        myUid = FirebaseAuth.getInstance().getUid();

        TextView tvTitle = findViewById(R.id.tv_title);
        tvTitle.setText(groupName != null ? groupName : "群組聊天");

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());

        recyclerView = findViewById(R.id.recycler_chat);
        etInput = findViewById(R.id.et_input);
        btnSend = findViewById(R.id.btn_send);

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setStackFromEnd(true);
        recyclerView.setLayoutManager(layoutManager);

        adapter = new ChatAdapter(messages, myUid);
        recyclerView.setAdapter(adapter);

        loadMyName();
        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void loadMyName() {
        FirebaseDatabase.getInstance().getReference("users").child(myUid)
                .child("displayName").get()
                .addOnSuccessListener(snap -> {
                    myName = snap.getValue(String.class);
                    if (myName == null) myName = "我";
                    startListening();
                })
                .addOnFailureListener(e -> {
                    myName = "我";
                    startListening();
                });
    }

    private void startListening() {
        messagesRef = FirebaseDatabase.getInstance()
                .getReference("messages").child(groupId);

        childEventListener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot snapshot, @Nullable String previousChildName) {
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
        String text = etInput.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;

        Message msg = new Message(myUid, myName, text, System.currentTimeMillis());
        messagesRef.push().setValue(msg);
        etInput.setText("");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (messagesRef != null && childEventListener != null) {
            messagesRef.removeEventListener(childEventListener);
        }
    }
}
