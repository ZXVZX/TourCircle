package fcu.app.tourcircle_v2.model;

public class User {
    public String uid;
    public String displayName;
    public String phone;
    public String bio;
    public double lat;
    public double lng;
    public long lastLocationUpdate;
    public String currentGroupId;

    public User() {}

    public User(String uid, String displayName, String phone) {
        this.uid = uid;
        this.displayName = displayName;
        this.phone = phone;
    }
}
