package tn.station.ski.skiers;

import java.time.LocalDate;
import java.util.List;

record SkierResponse(long id, String firstName, String lastName, LocalDate dateOfBirth, String city,
                     SubscriptionResponse subscription, List<Long> pisteIds) {
    static SkierResponse from(Skier skier) {
        var subscription = skier.subscription == null ? null : SubscriptionResponse.from(skier.subscription);
        return new SkierResponse(skier.numSkier, skier.firstName, skier.lastName, skier.dateOfBirth,
                skier.city, subscription, skier.pisteIds.stream().sorted().toList());
    }
}
