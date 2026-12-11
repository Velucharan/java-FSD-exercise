package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.EnumSet;
import java.util.Set;

/**
 * Bonus notifier added without changing RideService (Open/Closed Principle).
 */
public class WhatsAppNotifier implements Notifier {

    private static final Set<RideEvent> WHATSAPP_EVENTS = EnumSet.of(
            RideEvent.CAPTAIN_ASSIGNED,
            RideEvent.CAPTAIN_ARRIVED,
            RideEvent.RIDE_COMPLETED,
            RideEvent.PAYMENT_SUCCESS
    );

    private final NotificationLog log;

    public WhatsAppNotifier(NotificationLog log) {
        this.log = log;
    }

    @Override
    public boolean handles(RideEvent event) {
        return WHATSAPP_EVENTS.contains(event);
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        if (handles(event)) {
            log.record("WHATSAPP", recipient, event, message);
        }
    }
}
