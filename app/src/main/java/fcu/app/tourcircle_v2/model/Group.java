package fcu.app.tourcircle_v2.model;

import java.util.HashMap;
import java.util.Map;

public class Group {
    public String groupId;
    public String name;
    public String type;
    public String code;
    public String leaderId;
    public Map<String, Boolean> members = new HashMap<>();

    public Group() {}

    public Group(String groupId, String name, String type, String code, String leaderId) {
        this.groupId = groupId;
        this.name = name;
        this.type = type;
        this.code = code;
        this.leaderId = leaderId;
    }
}
