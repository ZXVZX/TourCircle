package fcu.app.tourcircle_v2;

import android.app.Application;

import com.google.firebase.database.FirebaseDatabase;

public class TourCircleApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseDatabase.getInstance().setPersistenceEnabled(true);
    }
}
