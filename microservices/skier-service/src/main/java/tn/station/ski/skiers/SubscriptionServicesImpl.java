package tn.station.ski.skiers;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SubscriptionServicesImpl {
    private final ISubscriptionRepository subscriptions;

    SubscriptionServicesImpl(ISubscriptionRepository subscriptions) {
        this.subscriptions = subscriptions;
    }

    @Transactional
    public SubscriptionResponse addSubscription(SubscriptionDTO input) {
        return SubscriptionResponse.from(subscriptions.save(Subscription.create(input)));
    }

    @Transactional
    public SubscriptionResponse updateSubscription(long id, SubscriptionDTO input) {
        var subscription = subscriptions.findById(id).orElseThrow(this::notFound);
        subscription.update(input);
        return SubscriptionResponse.from(subscription);
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse retrieveSubscriptionById(long id) {
        return SubscriptionResponse.from(subscriptions.findById(id).orElseThrow(this::notFound));
    }

    @Transactional(readOnly = true)
    public Page<SubscriptionResponse> retrieveSubscriptions(TypeSubscription type, LocalDate startFrom, LocalDate startTo,
                                                            Pageable pageable) {
        if (startFrom != null && startTo != null && startFrom.isAfter(startTo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Intervalle de dates invalide");
        }
        Specification<Subscription> filter = Specification.unrestricted();
        if (type != null) filter = filter.and((root, query, builder) -> builder.equal(root.get("typeSub"), type));
        if (startFrom != null) filter = filter.and((root, query, builder) -> builder.greaterThanOrEqualTo(root.get("startDate"), startFrom));
        if (startTo != null) filter = filter.and((root, query, builder) -> builder.lessThanOrEqualTo(root.get("startDate"), startTo));
        return subscriptions.findAll(filter, pageable).map(SubscriptionResponse::from);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Abonnement introuvable");
    }
}
