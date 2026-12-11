package tn.station.ski.skiers;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.persistence.*;

@Entity
class Subscription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long numSub;
    LocalDate startDate;
    LocalDate endDate;
    @Column(precision = 12, scale = 2)
    BigDecimal price;
    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    TypeSubscription typeSub;

    protected Subscription() {}

    static Subscription create(SubscriptionDTO input) {
        var subscription = new Subscription();
        subscription.update(input);
        subscription.endDate = switch (subscription.typeSub) {
            case ANNUAL -> subscription.startDate.plusYears(1);
            case SEMESTRIEL -> subscription.startDate.plusMonths(6);
            case MONTHLY -> subscription.startDate.plusMonths(1);
        };
        return subscription;
    }

    void update(SubscriptionDTO input) {
        startDate = input.startDate();
        endDate = input.endDate();
        price = input.price();
        typeSub = input.typeSub();
    }
}
