package fcu.app.tourcircle_v2.main.map;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.Circle;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import fcu.app.tourcircle_v2.BuildConfig;
import fcu.app.tourcircle_v2.R;
import fcu.app.tourcircle_v2.model.ItineraryItem;
import fcu.app.tourcircle_v2.model.User;
import fcu.app.tourcircle_v2.service.LocationService;

public class MapFragment extends Fragment implements OnMapReadyCallback {

    // Map state
    private GoogleMap googleMap;
    private final Map<String, Marker> memberMarkers = new HashMap<>();
    private final Map<String, ValueEventListener> userListeners = new HashMap<>();
    private Marker meetingPointMarker = null;
    private String currentGroupId, currentGroupName;
    private ValueEventListener membersListener;
    private boolean cameraInitialized = false;
    private boolean isLeader = false;
    private LatLng lastSelfLatLng = null;
    private boolean weatherFetched = false;

    // Location
    private FusedLocationProviderClient fusedClient;
    private LocationCallback selfCallback;

    // UI
    private TextView tvBannerGroup, tvBannerItinerary, tvWeather;
    private String pendingLocateUid = null;

    // Itinerary
    private final List<ItineraryItem> itineraryItems = new ArrayList<>();

    // Handlers
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable bannerUpdater = new Runnable() {
        @Override
        public void run() {
            updateBannerItinerary();
            mainHandler.postDelayed(this, 60_000);
        }
    };

    // SOS
    private long fragmentLoadTime;

    // Geofence
    private Circle geofenceCircle = null;
    private LatLng geofenceCenterPos = null;
    private double geofenceRadius = 0;
    private ValueEventListener geofenceListener;
    private final Set<String> outOfRangeMembers = new HashSet<>();
    private android.widget.ImageButton btnGeofence;

    // Permission launcher
    private final ActivityResultLauncher<String[]> locationPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fine = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarse = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    startLocationService();
                    startSelfLocationUpdates();
                } else {
                    Toast.makeText(requireContext(), "需要位置權限才能顯示成員位置", Toast.LENGTH_LONG).show();
                }
            });

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        fragmentLoadTime = System.currentTimeMillis();

        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
        currentGroupId = prefs.getString("current_group_id", null);
        currentGroupName = prefs.getString("current_group_name", "");

        tvBannerGroup = view.findViewById(R.id.tv_banner_group);
        tvBannerItinerary = view.findViewById(R.id.tv_banner_itinerary);
        tvWeather = view.findViewById(R.id.tv_weather);
        tvBannerGroup.setText(currentGroupName != null ? currentGroupName : "");

        fusedClient = LocationServices.getFusedLocationProviderClient(requireContext());

        // Locate button
        view.findViewById(R.id.btn_locate).setOnClickListener(v -> {
            if (googleMap != null && lastSelfLatLng != null) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(lastSelfLatLng, 16f));
            }
        });

        // SOS button
        view.findViewById(R.id.btn_sos).setOnClickListener(v -> confirmSos());

        // Geofence button (only visible to leader)
        btnGeofence = view.findViewById(R.id.btn_geofence);
        btnGeofence.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), GeofenceActivity.class)));

        SupportMapFragment mapFrag = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.map);
        if (mapFrag != null) mapFrag.getMapAsync(this);

        if (currentGroupId != null) {
            requestLocationPermissionThenStart();
            listenItinerary();
            listenForSos();
            loadLeaderStatus();
        }
        mainHandler.post(bannerUpdater);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);

        // Long press → set meeting point (leader only)
        googleMap.setOnMapLongClickListener(latLng -> {
            if (!isLeader || currentGroupId == null) return;
            new AlertDialog.Builder(requireContext())
                    .setTitle("設定集合點")
                    .setMessage("要將此處設為群組集合點嗎？")
                    .setPositiveButton("設定", (d, w) -> saveMeetingPoint(latLng))
                    .setNeutralButton("清除集合點", (d, w) -> clearMeetingPoint())
                    .setNegativeButton("取消", null)
                    .show();
        });

        // Info window click → navigate to meeting point
        googleMap.setOnInfoWindowClickListener(marker -> {
            if (marker == meetingPointMarker) {
                LatLng pos = marker.getPosition();
                Intent intent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("google.navigation:q=" + pos.latitude + "," + pos.longitude));
                startActivity(intent);
            }
        });

        if (currentGroupId != null) {
            listenToMemberLocations();
            listenMeetingPoint();
            listenGeofence();
        }

        if (pendingLocateUid != null) {
            locateToMember(pendingLocateUid);
            pendingLocateUid = null;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        SharedPreferences prefs = requireActivity()
                .getSharedPreferences("tc_prefs", Context.MODE_PRIVATE);
        String uid = prefs.getString("locate_uid", null);
        if (uid != null) {
            prefs.edit().remove("locate_uid").apply();
            if (googleMap != null) {
                locateToMember(uid);
            } else {
                pendingLocateUid = uid;
            }
        }
    }

    private void locateToMember(String uid) {
        Marker marker = memberMarkers.get(uid);
        if (marker != null) {
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(marker.getPosition(), 16f));
            marker.showInfoWindow();
            return;
        }
        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        Double lat = snapshot.child("lat").getValue(Double.class);
                        Double lng = snapshot.child("lng").getValue(Double.class);
                        if (lat == null || lat == 0 || googleMap == null) return;
                        googleMap.animateCamera(CameraUpdateFactory
                                .newLatLngZoom(new LatLng(lat, lng), 16f));
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mainHandler.removeCallbacks(bannerUpdater);
        if (fusedClient != null && selfCallback != null) {
            fusedClient.removeLocationUpdates(selfCallback);
        }
        if (currentGroupId != null && membersListener != null) {
            FirebaseDatabase.getInstance().getReference("groups")
                    .child(currentGroupId).child("members")
                    .removeEventListener(membersListener);
        }
        if (currentGroupId != null && geofenceListener != null) {
            FirebaseDatabase.getInstance().getReference("groups")
                    .child(currentGroupId).child("geofence")
                    .removeEventListener(geofenceListener);
        }
        for (Map.Entry<String, ValueEventListener> e : userListeners.entrySet()) {
            FirebaseDatabase.getInstance().getReference("users")
                    .child(e.getKey()).removeEventListener(e.getValue());
        }
        userListeners.clear();
        memberMarkers.clear();
    }

    // ── Feature 1: Meeting Point ───────────────────────────────────────────────

    private void loadLeaderStatus() {
        FirebaseDatabase.getInstance().getReference("groups").child(currentGroupId)
                .child("leaderId").get()
                .addOnSuccessListener(snap -> {
                    String leaderId = snap.getValue(String.class);
                    String myUid = FirebaseAuth.getInstance().getUid();
                    isLeader = leaderId != null && leaderId.equals(myUid);
                    if (isLeader && btnGeofence != null) {
                        btnGeofence.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void listenMeetingPoint() {
        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("meetingPoint")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (!isAdded() || googleMap == null) return;
                        Double lat = snapshot.child("lat").getValue(Double.class);
                        Double lng = snapshot.child("lng").getValue(Double.class);

                        if (lat == null || lng == null) {
                            if (meetingPointMarker != null) { meetingPointMarker.remove(); meetingPointMarker = null; }
                            return;
                        }
                        LatLng pos = new LatLng(lat, lng);
                        if (meetingPointMarker != null) {
                            meetingPointMarker.setPosition(pos);
                        } else {
                            meetingPointMarker = googleMap.addMarker(new MarkerOptions()
                                    .position(pos)
                                    .title("📍 集合點（點此導航）")
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
                        }
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void saveMeetingPoint(LatLng pos) {
        Map<String, Object> data = new HashMap<>();
        data.put("lat", pos.latitude);
        data.put("lng", pos.longitude);
        data.put("setBy", FirebaseAuth.getInstance().getUid());
        data.put("timestamp", System.currentTimeMillis());
        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("meetingPoint").setValue(data);
        Toast.makeText(requireContext(), "集合點已設定，成員可點標記導航前往", Toast.LENGTH_SHORT).show();
    }

    private void clearMeetingPoint() {
        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("meetingPoint").removeValue();
    }

    // ── Feature 3: SOS ────────────────────────────────────────────────────────

    private void confirmSos() {
        new AlertDialog.Builder(requireContext())
                .setTitle("🆘 發送緊急求助")
                .setMessage("確定要發送緊急求助給所有群組成員嗎？")
                .setPositiveButton("發送", (d, w) -> sendSos())
                .setNegativeButton("取消", null)
                .show();
    }

    private void sendSos() {
        if (lastSelfLatLng == null || currentGroupId == null) {
            Toast.makeText(requireContext(), "無法取得位置，請稍後再試", Toast.LENGTH_SHORT).show();
            return;
        }
        String myUid = FirebaseAuth.getInstance().getUid();
        String myName = requireActivity().getSharedPreferences("tc_prefs", Context.MODE_PRIVATE)
                .getString("my_display_name", "成員");

        Map<String, Object> sos = new HashMap<>();
        sos.put("uid", myUid);
        sos.put("name", myName);
        sos.put("lat", lastSelfLatLng.latitude);
        sos.put("lng", lastSelfLatLng.longitude);
        sos.put("timestamp", System.currentTimeMillis());

        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("sos").push().setValue(sos);

        Toast.makeText(requireContext(), "緊急求助已發送", Toast.LENGTH_SHORT).show();
    }

    private void listenForSos() {
        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("sos")
                .addChildEventListener(new ChildEventListener() {
                    @Override
                    public void onChildAdded(@NonNull DataSnapshot snap, @Nullable String prev) {
                        if (!isAdded()) return;
                        String senderUid = snap.child("uid").getValue(String.class);
                        Long ts = snap.child("timestamp").getValue(Long.class);
                        String myUid = FirebaseAuth.getInstance().getUid();

                        if (senderUid == null || senderUid.equals(myUid)) return;
                        if (ts == null || ts < fragmentLoadTime) return;

                        String name = snap.child("name").getValue(String.class);
                        Double lat = snap.child("lat").getValue(Double.class);
                        Double lng = snap.child("lng").getValue(Double.class);

                        double fLat = lat != null ? lat : 0;
                        double fLng = lng != null ? lng : 0;

                        mainHandler.post(() -> {
                            if (!isAdded()) return;
                            // Show SOS marker
                            if (googleMap != null && fLat != 0) {
                                googleMap.addMarker(new MarkerOptions()
                                        .position(new LatLng(fLat, fLng))
                                        .title("🆘 " + name + " 緊急求助")
                                        .icon(BitmapDescriptorFactory.defaultMarker(
                                                BitmapDescriptorFactory.HUE_RED)));
                            }
                            // Show alert dialog
                            new AlertDialog.Builder(requireContext())
                                    .setTitle("🆘 緊急求助！")
                                    .setMessage((name != null ? name : "成員") + " 發出了緊急求助！\n請立即前往確認。")
                                    .setPositiveButton("導航過去", (d, w) -> {
                                        if (fLat != 0) {
                                            Intent intent = new Intent(Intent.ACTION_VIEW,
                                                    Uri.parse("google.navigation:q=" + fLat + "," + fLng));
                                            startActivity(intent);
                                        }
                                    })
                                    .setNegativeButton("關閉", null)
                                    .show();
                        });
                    }
                    @Override public void onChildChanged(@NonNull DataSnapshot s, @Nullable String p) {}
                    @Override public void onChildRemoved(@NonNull DataSnapshot s) {}
                    @Override public void onChildMoved(@NonNull DataSnapshot s, @Nullable String p) {}
                    @Override public void onCancelled(@NonNull DatabaseError e) {}
                });
    }

    // ── Feature 5: Weather ────────────────────────────────────────────────────

    private void fetchWeather(double lat, double lng) {
        new Thread(() -> {
            try {
                String urlStr = "https://api.open-meteo.com/v1/forecast"
                        + "?latitude=" + lat
                        + "&longitude=" + lng
                        + "&current=temperature_2m,weathercode"
                        + "&timezone=auto";

                HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(10000);

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONObject current = new JSONObject(sb.toString()).getJSONObject("current");
                double temp = current.getDouble("temperature_2m");
                int code = current.getInt("weathercode");
                String display = getWeatherEmoji(code) + " " + (int) temp + "°C";

                mainHandler.post(() -> { if (tvWeather != null) tvWeather.setText(display); });
            } catch (Exception ignored) {}
        }).start();
    }

    private String getWeatherEmoji(int code) {
        if (code == 0) return "☀️";
        if (code <= 3) return "⛅";
        if (code <= 48) return "🌫️";
        if (code <= 67) return "🌧️";
        if (code <= 77) return "❄️";
        if (code <= 82) return "🌦️";
        return "⛈️";
    }

    // ── Real-time self location ────────────────────────────────────────────────

    private void startSelfLocationUpdates() {
        LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000)
                .setMinUpdateIntervalMillis(1000)
                .build();

        selfCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                android.location.Location loc = result.getLastLocation();
                if (loc == null || googleMap == null) return;

                String myUid = FirebaseAuth.getInstance().getUid();
                if (myUid == null) return;

                LatLng pos = new LatLng(loc.getLatitude(), loc.getLongitude());
                lastSelfLatLng = pos;

                String myName = requireActivity().getSharedPreferences("tc_prefs", Context.MODE_PRIVATE)
                        .getString("my_display_name", "我");

                if (memberMarkers.containsKey(myUid)) {
                    memberMarkers.get(myUid).setPosition(pos);
                } else {
                    Marker m = googleMap.addMarker(new MarkerOptions()
                            .position(pos)
                            .title(myName)
                            .icon(makeMarkerIcon(myName, true)));
                    if (m != null) memberMarkers.put(myUid, m);
                }

                if (!cameraInitialized) {
                    googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 16f));
                    cameraInitialized = true;
                }

                // Fetch weather once
                if (!weatherFetched) {
                    weatherFetched = true;
                    fetchWeather(loc.getLatitude(), loc.getLongitude());
                }

                // Check self against geofence
                checkSelfGeofence(pos);
            }
        };

        try {
            fusedClient.requestLocationUpdates(req, selfCallback, Looper.getMainLooper());
        } catch (SecurityException ignored) {}
    }

    // ── Firebase member locations (others) ────────────────────────────────────

    private void listenToMemberLocations() {
        membersListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                for (DataSnapshot snap : snapshot.getChildren()) {
                    String uid = snap.getKey();
                    if (!userListeners.containsKey(uid)) listenToUserLocation(uid);
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("members")
                .addValueEventListener(membersListener);
    }

    private void listenToUserLocation(String uid) {
        if (uid != null && uid.equals(FirebaseAuth.getInstance().getUid())) return;

        ValueEventListener listener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (googleMap == null) return;
                User user = snapshot.getValue(User.class);
                if (user == null || user.lat == 0) return;

                LatLng pos = new LatLng(user.lat, user.lng);
                String name = user.displayName != null ? user.displayName : uid;

                if (memberMarkers.containsKey(uid)) {
                    memberMarkers.get(uid).setPosition(pos);
                } else {
                    Marker m = googleMap.addMarker(new MarkerOptions()
                            .position(pos)
                            .title(name)
                            .icon(makeMarkerIcon(name, false)));
                    if (m != null) memberMarkers.put(uid, m);
                }
                checkMemberGeofence(uid, name, pos);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        };
        userListeners.put(uid, listener);
        FirebaseDatabase.getInstance().getReference("users").child(uid)
                .addValueEventListener(listener);
    }

    // ── Custom marker bitmap ──────────────────────────────────────────────────

    private BitmapDescriptor makeMarkerIcon(String name, boolean isSelf) {
        float dp = getResources().getDisplayMetrics().density;
        int circle = (int) (44 * dp);
        String label = name != null ? (name.length() > 6 ? name.substring(0, 6) : name) : "";

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTextSize(11 * dp);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.CENTER);
        int labelW = (int) textPaint.measureText(label) + (int) (16 * dp);
        int totalW = Math.max(circle, labelW);
        int totalH = circle + (int) (20 * dp);

        Bitmap bmp = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        float cx = totalW / 2f, cy = circle / 2f, r = circle / 2f;

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(0x33000000);
        canvas.drawCircle(cx + dp, cy + dp * 2, r, shadow);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(isSelf ? 0xFF1565C0 : 0xFF1B6B3A);
        canvas.drawCircle(cx, cy, r, fill);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setColor(0xFFFFFFFF);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(2 * dp);
        canvas.drawCircle(cx, cy, r - dp, border);

        Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
        icon.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx, cy - r * 0.18f, r * 0.28f, icon);
        canvas.drawArc(new RectF(cx - r * 0.38f, cy + r * 0.08f, cx + r * 0.38f, cy + r * 0.78f),
                0, 180, true, icon);

        Paint labelBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelBg.setColor(isSelf ? 0xEE1565C0 : 0xEE1B6B3A);
        canvas.drawRoundRect(new RectF(cx - labelW / 2f, circle + dp * 2, cx + labelW / 2f, totalH - dp),
                4 * dp, 4 * dp, labelBg);

        textPaint.setColor(0xFFFFFFFF);
        canvas.drawText(label, cx, totalH - dp * 5, textPaint);

        return BitmapDescriptorFactory.fromBitmap(bmp);
    }

    // ── Itinerary banner ──────────────────────────────────────────────────────

    private void listenItinerary() {
        FirebaseDatabase.getInstance().getReference("itinerary").child(currentGroupId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        itineraryItems.clear();
                        for (DataSnapshot s : snapshot.getChildren()) {
                            ItineraryItem item = s.getValue(ItineraryItem.class);
                            if (item != null) itineraryItems.add(item);
                        }
                        updateBannerItinerary();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void updateBannerItinerary() {
        if (!isAdded()) return;
        ItineraryItem cur = getCurrentItem();
        if (cur != null) {
            String t = (cur.time != null && !cur.time.isEmpty()) ? cur.time + " " : "";
            tvBannerItinerary.setText("目前行程：" + t + cur.title);
        } else {
            tvBannerItinerary.setText("目前無行程");
        }
    }

    private ItineraryItem getCurrentItem() {
        Calendar now = Calendar.getInstance();
        int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        ItineraryItem best = null;
        int bestDiff = Integer.MAX_VALUE;
        for (ItineraryItem item : itineraryItems) {
            if (item.completed || item.time == null || item.time.isEmpty()) continue;
            try {
                String[] p = item.time.split(":");
                int m = Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
                int diff = m - nowMin;
                if (diff >= -30 && diff < bestDiff) { bestDiff = diff; best = item; }
            } catch (Exception ignored) {}
        }
        if (best == null) for (ItineraryItem item : itineraryItems) {
            if (!item.completed) { best = item; break; }
        }
        return best;
    }

    // ── Geofence ──────────────────────────────────────────────────────────────

    private void listenGeofence() {
        geofenceListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded() || googleMap == null) return;
                Double lat = snapshot.child("lat").getValue(Double.class);
                Double lng = snapshot.child("lng").getValue(Double.class);
                Double r = snapshot.child("radius").getValue(Double.class);

                if (lat == null || r == null || r <= 0) {
                    if (geofenceCircle != null) { geofenceCircle.remove(); geofenceCircle = null; }
                    geofenceCenterPos = null;
                    geofenceRadius = 0;
                    outOfRangeMembers.clear();
                    return;
                }
                geofenceCenterPos = new LatLng(lat, lng != null ? lng : 0);
                geofenceRadius = r;
                updateGeofenceCircle();
                // Re-check self position immediately
                if (lastSelfLatLng != null) checkSelfGeofence(lastSelfLatLng);
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {}
        };
        FirebaseDatabase.getInstance().getReference("groups")
                .child(currentGroupId).child("geofence")
                .addValueEventListener(geofenceListener);
    }

    private void updateGeofenceCircle() {
        if (googleMap == null || geofenceCenterPos == null || geofenceRadius <= 0) return;
        if (geofenceCircle == null) {
            geofenceCircle = googleMap.addCircle(new CircleOptions()
                    .center(geofenceCenterPos)
                    .radius(geofenceRadius)
                    .strokeColor(0xFF4CAF50)
                    .fillColor(0x2244BB77)
                    .strokeWidth(4f));
        } else {
            geofenceCircle.setCenter(geofenceCenterPos);
            geofenceCircle.setRadius(geofenceRadius);
            geofenceCircle.setVisible(true);
        }
    }

    private void checkSelfGeofence(LatLng pos) {
        if (geofenceCenterPos == null || geofenceRadius <= 0 || geofenceCircle == null) return;
        float[] result = new float[1];
        android.location.Location.distanceBetween(
                pos.latitude, pos.longitude,
                geofenceCenterPos.latitude, geofenceCenterPos.longitude, result);
        boolean outside = result[0] > geofenceRadius;
        geofenceCircle.setStrokeColor(outside ? 0xFFE53935 : 0xFF4CAF50);
        geofenceCircle.setFillColor(outside ? 0x22E53935 : 0x2244BB77);
    }

    private void checkMemberGeofence(String uid, String name, LatLng pos) {
        if (!isLeader || geofenceCenterPos == null || geofenceRadius <= 0) return;
        String myUid = FirebaseAuth.getInstance().getUid();
        if (uid.equals(myUid)) return;

        float[] result = new float[1];
        android.location.Location.distanceBetween(
                pos.latitude, pos.longitude,
                geofenceCenterPos.latitude, geofenceCenterPos.longitude, result);
        boolean outside = result[0] > geofenceRadius;

        if (outside && !outOfRangeMembers.contains(uid)) {
            outOfRangeMembers.add(uid);
            mainHandler.post(() -> {
                if (!isAdded()) return;
                new AlertDialog.Builder(requireContext())
                        .setTitle("⚠️ 成員越出圍欄")
                        .setMessage("「" + name + "」已離開電子圍欄範圍！")
                        .setPositiveButton("確認", null)
                        .show();
            });
        } else if (!outside) {
            outOfRangeMembers.remove(uid);
        }
    }

    // ── Permissions & service ─────────────────────────────────────────────────

    private void requestLocationPermissionThenStart() {
        boolean fine = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (fine || coarse) {
            startLocationService();
            startSelfLocationUpdates();
        } else {
            locationPermLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void startLocationService() {
        Intent intent = new Intent(requireContext(), LocationService.class);
        intent.putExtra("groupId", currentGroupId);
        ContextCompat.startForegroundService(requireContext(), intent);
    }
}
