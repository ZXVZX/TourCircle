package fcu.app.tourcircle_v2.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;

import fcu.app.tourcircle_v2.R;

public class LocationService extends Service {

    private static final String CHANNEL_ID = "location_channel";
    private static final String SOS_CHANNEL_ID = "sos_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final int SOS_NOTIFICATION_ID = 9001;
    private static final long INTERVAL_MS = 15000;

    private FusedLocationProviderClient fusedClient;
    private LocationCallback locationCallback;
    private ChildEventListener sosListener;
    private String currentGroupId;
    private long serviceStartTime;

    @Override
    public void onCreate() {
        super.onCreate();
        fusedClient = LocationServices.getFusedLocationProviderClient(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        serviceStartTime = System.currentTimeMillis();
        if (intent != null) currentGroupId = intent.getStringExtra("groupId");

        createNotificationChannels();
        startForeground(NOTIFICATION_ID, buildLocationNotification());
        startLocationUpdates();
        startSosListener();
        return START_STICKY;
    }

    private void startLocationUpdates() {
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MS)
                .setMinUpdateIntervalMillis(INTERVAL_MS)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null || currentGroupId == null) return;
                android.location.Location loc = result.getLastLocation();
                if (loc == null) return;

                String uid = FirebaseAuth.getInstance().getUid();
                if (uid == null) return;

                FirebaseDatabase.getInstance().getReference("users").child(uid)
                        .child("lat").setValue(loc.getLatitude());
                FirebaseDatabase.getInstance().getReference("users").child(uid)
                        .child("lng").setValue(loc.getLongitude());
                FirebaseDatabase.getInstance().getReference("users").child(uid)
                        .child("lastLocationUpdate").setValue(System.currentTimeMillis());
            }
        };

        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
        } catch (SecurityException e) {
            stopSelf();
        }
    }

    private void startSosListener() {
        if (currentGroupId == null) return;
        sosListener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot snapshot, @Nullable String prev) {
                String senderUid = snapshot.child("uid").getValue(String.class);
                Long ts = snapshot.child("timestamp").getValue(Long.class);
                String myUid = FirebaseAuth.getInstance().getUid();

                if (senderUid == null || senderUid.equals(myUid)) return;
                if (ts == null || ts < serviceStartTime) return;

                String name = snapshot.child("name").getValue(String.class);
                showSosNotification(name != null ? name : "成員");
            }
            @Override public void onChildChanged(@NonNull DataSnapshot s, @Nullable String p) {}
            @Override public void onChildRemoved(@NonNull DataSnapshot s) {}
            @Override public void onChildMoved(@NonNull DataSnapshot s, @Nullable String p) {}
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };

        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("sos")
                .addChildEventListener(sosListener);
    }

    private void showSosNotification(String senderName) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        Notification notification = new NotificationCompat.Builder(this, SOS_CHANNEL_ID)
                .setContentTitle("🆘 緊急求助！")
                .setContentText(senderName + " 發出了緊急求助，請立即開啟 App 查看位置！")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setVibrate(new long[]{0, 500, 200, 500})
                .build();
        nm.notify(SOS_NOTIFICATION_ID, notification);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (fusedClient != null && locationCallback != null) {
            fusedClient.removeLocationUpdates(locationCallback);
        }
        if (currentGroupId != null && sosListener != null) {
            FirebaseDatabase.getInstance().getReference("groups")
                    .child(currentGroupId).child("sos")
                    .removeEventListener(sosListener);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, "位置共享", NotificationManager.IMPORTANCE_LOW));
            NotificationChannel sos = new NotificationChannel(
                    SOS_CHANNEL_ID, "緊急求助", NotificationManager.IMPORTANCE_HIGH);
            sos.enableVibration(true);
            nm.createNotificationChannel(sos);
        }
    }

    private Notification buildLocationNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("TourCircle")
                .setContentText("正在與群組成員共享位置")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }
}
