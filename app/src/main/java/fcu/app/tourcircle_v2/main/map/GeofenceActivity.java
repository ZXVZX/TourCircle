package fcu.app.tourcircle_v2.main.map;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Circle;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

import fcu.app.tourcircle_v2.R;

public class GeofenceActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int MIN_RADIUS = 100;

    private GoogleMap mMap;
    private Circle previewCircle;
    private LatLng center;
    private double radius = 500;
    private String groupId;
    private TextView tvRadiusLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_geofence);

        groupId = getSharedPreferences("tc_prefs", Context.MODE_PRIVATE)
                .getString("current_group_id", null);

        if (groupId == null) {
            Toast.makeText(this, "無法取得群組資訊", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvRadiusLabel = findViewById(R.id.tv_radius_label);

        SeekBar seekBar = findViewById(R.id.seekbar_radius);
        // seekBar max=2900, so radius = progress + 100 (range 100~3000)
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                radius = progress + MIN_RADIUS;
                tvRadiusLabel.setText("半徑：" + (int) radius + " 公尺");
                if (previewCircle != null) previewCircle.setRadius(radius);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });

        findViewById(R.id.btn_confirm_geofence).setOnClickListener(v -> saveGeofence());
        findViewById(R.id.btn_clear_geofence).setOnClickListener(v -> clearGeofence());

        SupportMapFragment mapFrag = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.map_geofence);
        if (mapFrag != null) mapFrag.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        // Default center: Feng Chia area, will override with existing geofence or current location
        center = new LatLng(24.1797, 120.6437);

        loadExistingGeofence();

        // Tap to reposition circle center
        mMap.setOnMapClickListener(latLng -> {
            center = latLng;
            if (previewCircle != null) {
                previewCircle.setCenter(center);
            }
        });
    }

    private void loadExistingGeofence() {
        FirebaseDatabase.getInstance().getReference("groups")
                .child(groupId).child("geofence")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Double savedLat = snapshot.child("lat").getValue(Double.class);
                        Double savedLng = snapshot.child("lng").getValue(Double.class);
                        Double savedRadius = snapshot.child("radius").getValue(Double.class);

                        if (savedLat != null && savedRadius != null && savedRadius > 0) {
                            center = new LatLng(savedLat, savedLng != null ? savedLng : 0);
                            radius = savedRadius;
                            tvRadiusLabel.setText("半徑：" + (int) radius + " 公尺");
                            SeekBar sb = findViewById(R.id.seekbar_radius);
                            sb.setProgress((int) radius - MIN_RADIUS);
                        } else {
                            // Try to use meeting point
                            loadMeetingPointOrCurrentLocation();
                            return;
                        }
                        showCircle();
                    }
                    @Override public void onCancelled(@NonNull DatabaseError e) {}
                });
    }

    private void loadMeetingPointOrCurrentLocation() {
        FirebaseDatabase.getInstance().getReference("groups")
                .child(groupId).child("meetingPoint")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Double lat = snapshot.child("lat").getValue(Double.class);
                        Double lng = snapshot.child("lng").getValue(Double.class);
                        if (lat != null) {
                            center = new LatLng(lat, lng != null ? lng : 0);
                            showCircle();
                        } else {
                            useCurrentLocation();
                        }
                    }
                    @Override public void onCancelled(@NonNull DatabaseError e) { showCircle(); }
                });
    }

    private void useCurrentLocation() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            FusedLocationProviderClient fused = LocationServices.getFusedLocationProviderClient(this);
            fused.getLastLocation().addOnSuccessListener(loc -> {
                if (loc != null) center = new LatLng(loc.getLatitude(), loc.getLongitude());
                showCircle();
            });
        } else {
            showCircle();
        }
    }

    private void showCircle() {
        if (mMap == null || center == null) return;
        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(center, 15f));
        if (previewCircle != null) previewCircle.remove();
        previewCircle = mMap.addCircle(new CircleOptions()
                .center(center)
                .radius(radius)
                .strokeColor(Color.parseColor("#059669"))
                .fillColor(Color.parseColor("#33059669"))
                .strokeWidth(5f));
    }

    private void saveGeofence() {
        if (center == null) {
            Toast.makeText(this, "請先在地圖上點選圍欄中心", Toast.LENGTH_SHORT).show();
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("lat", center.latitude);
        data.put("lng", center.longitude);
        data.put("radius", radius);
        data.put("timestamp", System.currentTimeMillis());

        FirebaseDatabase.getInstance().getReference("groups")
                .child(groupId).child("geofence")
                .setValue(data)
                .addOnSuccessListener(v -> {
                    Toast.makeText(this, "電子圍欄已啟用（半徑 " + (int) radius + " 公尺）", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "儲存失敗：" + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    private void clearGeofence() {
        FirebaseDatabase.getInstance().getReference("groups")
                .child(groupId).child("geofence")
                .removeValue()
                .addOnSuccessListener(v -> {
                    Toast.makeText(this, "電子圍欄已清除", Toast.LENGTH_SHORT).show();
                    finish();
                });
    }
}
