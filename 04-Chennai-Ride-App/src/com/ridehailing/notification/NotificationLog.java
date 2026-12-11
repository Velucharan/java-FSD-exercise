package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class NotificationLog {

    private final List<String> entries = new ArrayList<>();
    private final List<String> userIds = new ArrayList<>();

    public void record(String channel, User recipient, RideEvent event, String message) {
        String formatted = "[" + channel + " -> " + recipient.getName() + " (" + recipient.getId() + ") | "
                + event + "] " + message;
        entries.add(formatted);
        userIds.add(recipient.getId());
    }

    public List<String> allEntries() {
        return Collections.unmodifiableList(entries);
    }

    public List<String> entriesForUser(String userId) {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            if (userIds.get(i).equals(userId)) {
                result.add(entries.get(i));
            }
        }
        return Collections.unmodifiableList(result);
    }
}
