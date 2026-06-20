package fcu.app.tourcircle_v2.model;

public class ItineraryItem {
    public String itemId;
    public String title;
    public String description;
    public String time;
    public String locationName;
    public boolean completed;
    public int order;

    public ItineraryItem() {}

    public ItineraryItem(String title, String description, String time, String locationName, int order) {
        this.title = title;
        this.description = description;
        this.time = time;
        this.locationName = locationName;
        this.order = order;
        this.completed = false;
    }
}
