package com.ridehailing.model.vehicle;

public abstract class Cab extends Vehicle {

    protected Cab(String registrationNumber, String model) {
        super(registrationNumber, model);
    }

    protected Cab(String registrationNumber, String model, String colour) {
        super(registrationNumber, model, colour);
    }

    @Override
    public double averageSpeedKmph() {
        return 40.0;
    }

    @Override
    public double peakSpeedKmph() {
        return 32.0;
    }

    public boolean hasAirConditioning() {
        return true;
    }

    public abstract int luggageCapacity();

    @Override
    public String toString() {
        return super.toString() + " [AC, luggage=" + luggageCapacity() + "]";
    }
}
