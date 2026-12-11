# Chennai Ride App (Core Java 17 OOPs Assignment)

Pure JDK 17 ride-hailing business engine for Chennai supporting Bike, Auto, Cab Economy, and Cab Premium rides with deterministic simulated time, `BigDecimal` money arithmetic, surge pricing, captain matching, OTP trip verification, mid-trip route updates, polymorphic payments, notifications, ratings, and balanced end-of-day accounting.

## How to Compile & Run

**Windows (`build.bat`):**
```cmd
cd 04-OOPs-Chennai-Ride-App
build.bat
```

**macOS / Linux (`build.sh`):**
```bash
cd 04-OOPs-Chennai-Ride-App
chmod +x build.sh
./build.sh
```

Both scripts compile cleanly using `javac --release 17` with zero external libraries, run `com.ridehailing.check.SelfCheck`, and execute the 12-scenario simulated day in `com.ridehailing.app.ChennaiRideApp`. Full captured output is saved in [output.txt](output.txt).

## Where Each OOPs Concept Appears

| OOPs Concept | Implementation in This Project |
|---|---|
| Encapsulation | Private fields across all models; `Ride` exposes **no `setStatus()`** — status transitions occur strictly via `assignCaptain()`, `markArrived()`, `start()`, `markPaymentPending()`, `complete()`, and `cancel()`. |
| Abstraction (abstract class) | `User`, `Vehicle`, and `Cab` define shared contracts and state while remaining abstract. |
| Abstraction (interface) | `Payable` (`model.payment`) and `Notifier` (`notification`). |
| Hierarchical inheritance | `User -> Customer / Captain`; `Vehicle -> Bike / Auto / Cab`. |
| Multilevel inheritance | `Vehicle -> Cab -> CabEconomy / CabPremium` (`CabPremium` overrides `averageSpeedKmph()`). |
| Runtime polymorphism | `Vehicle.calculateBaseFare(double, long)` is `final` and invokes overridden `baseFare()`, `perKmRate()`, `perMinuteRate()`, and `minimumFare()`. |
| Dynamic dispatch | `PaymentService.processPayment(...)` calls `payable.pay(amount)` without `instanceof`; `RideService.dispatchNotification(...)` loops over `List<Notifier>` calling `handles()` and `notify()`. |
| Method overloading | Three `this(...)`-chained `Captain` constructors, three `Money.of(...)` factories, and three overloaded `RideService.bookRide(...)` methods. |
| Composition | `Captain` holds a required `final Vehicle`. |
| Aggregation | `Ride` references an existing `Customer` and `Captain`. |
| Immutability / value object | `Money`, `Location`, `RideRequest`, `FareEstimate`, `FareReceipt`, `OutstandingFee`, and `TimelineEntry`. |
| Enums with fields & methods | `VehicleType`, `RideStatus`, `CaptainStatus`, `CancellationReason` (nested `Party`), `PaymentMethod`, `PaymentStatus`, `RideEvent`. |
| `static` members | `Money.ZERO`, `FareReceipt.GST_PERCENT`, `EarningsService.COMMISSION_PERCENT`, and `AtomicInteger` ID counters (`CUS-1001`, `CAP-2001`, `RIDE-5001`). |
| `final` keyword | `final` value classes (`Money`, `Location`), leaf vehicles (`Bike`, `Auto`, `CabEconomy`, `CabPremium`), `Vehicle.calculateBaseFare()`, and `User.equals()`/`hashCode()`. |
| `equals` / `hashCode` / `toString` | Entity identity by `id` in `User` and `Ride`; registration number in `Vehicle`; coordinate equality in `Location`; scale-insensitive BigDecimal equality in `Money`; `Cab.toString()` reusing `super.toString()`. |
| Custom exceptions | Checked `RideHailingException` hierarchy with 10 business outcome subclasses. |

## Checked vs. Unchecked Exceptions Design Choice

- **Checked (`RideHailingException` subclasses):** Used for recoverable *business outcomes* that callers must explicitly handle and present cleanly to users (e.g., `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `InvalidOtpException` carrying remaining attempts, `InsufficientWalletBalanceException` carrying balance & required amount).
- **Unchecked (`IllegalArgumentException`, `IllegalStateException`, `UnsupportedOperationException`):** Used for *programming errors / invariant violations* that should never be disguised as normal business flows — such as negative `Money`, invalid TN registration plates, invalid phone format, reusing a single-use `Payable`, requesting another customer's OTP, or mutating unmodifiable `rideHistory`.

## Class Architecture (Mermaid)

```mermaid
classDiagram
    class User {
        <<abstract>>
        -String id
        +getRole()* String
        #moveTo(Location)
        +equals(Object) boolean
    }
    User <|-- Customer
    User <|-- Captain

    class Vehicle {
        <<abstract>>
        -String registrationNumber
        +calculateBaseFare(double, long) Money
        +getType()* VehicleType
    }
    Vehicle <|-- Bike
    Vehicle <|-- Auto
    Vehicle <|-- Cab
    Cab <|-- CabEconomy
    Cab <|-- CabPremium

    Captain --> Vehicle : composition (final)
    Ride --> Customer : aggregation
    Ride --> Captain : aggregation
    Ride *-- FareReceipt : immutable receipt

    class Payable {
        <<interface>>
        +pay(Money) PaymentStatus
    }
    Payable <|.. UpiPayment
    Payable <|.. CashPayment
    Payable <|.. WalletPayment

    class Notifier {
        <<interface>>
        +notify(User, RideEvent, String)
    }
    Notifier <|.. PushNotifier
    Notifier <|.. SmsNotifier
    Notifier <|.. WhatsAppNotifier
```
