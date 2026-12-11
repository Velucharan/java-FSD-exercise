package com.ridehailing.time;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Deterministic simulated clock driven explicitly by scenarios so every run matches.
 */
public final class SimulatedClock {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");
    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime initialTime) {
        this.currentTime = Objects.requireNonNull(initialTime, "Initial time cannot be null");
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public LocalDate today() {
        return currentTime.toLocalDate();
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards: " + minutes);
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
    }

    public void setTime(LocalDateTime newTime) {
        Objects.requireNonNull(newTime, "Time cannot be null");
        if (newTime.isBefore(this.currentTime)) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards");
        }
        this.currentTime = newTime;
    }

    public String formattedTime() {
        return currentTime.format(TIME_FMT);
    }
}
