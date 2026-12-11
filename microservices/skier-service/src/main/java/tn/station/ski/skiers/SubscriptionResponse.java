package tn.station.ski.skiers;

import java.math.BigDecimal;
import java.time.LocalDate;

record SubscriptionResponse(long id, LocalDate startDate, LocalDate endDate, BigDecimal price, TypeSubscription typeSub) {
    static SubscriptionResponse from(Subscription subscription) {
        return new SubscriptionResponse(subscription.numSub, subscription.startDate, subscription.endDate,
                subscription.price, subscription.typeSub);
    }
}
