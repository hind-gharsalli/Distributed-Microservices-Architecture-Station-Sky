package tn.station.ski.skiers;

import java.time.LocalDate;
import java.time.Period;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SkierServicesImpl {
    private final ISkierRepository skiers;
    private final ISubscriptionRepository subscriptions;

    SkierServicesImpl(ISkierRepository skiers, ISubscriptionRepository subscriptions) {
        this.skiers = skiers;
        this.subscriptions = subscriptions;
    }

    @Transactional
    public SkierResponse addSkier(SkierDTO input) {
        return SkierResponse.from(skiers.save(new Skier(input)));
    }

    @Transactional(readOnly = true)
    public SkierResponse retrieveSkier(long id) {
        return SkierResponse.from(skiers.findById(id).orElseThrow(this::skierNotFound));
    }

    @Transactional(readOnly = true)
    public Page<SkierResponse> retrieveAllSkiers(TypeSubscription type, Pageable pageable) {
        var page = type == null ? skiers.findAll(pageable) : skiers.findBySubscription_TypeSub(type, pageable);
        return page.map(SkierResponse::from);
    }

    @Transactional
    public void assignSkierToSubscription(long skierId, long subscriptionId) {
        var subscription = subscriptions.lockById(subscriptionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Abonnement introuvable"));
        var skier = skiers.lockById(skierId).orElseThrow(this::skierNotFound);
        if (skiers.existsBySubscription_NumSubAndNumSkierNot(subscriptionId, skierId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Abonnement déjà associé à un autre skieur");
        }
        skier.subscription = subscription;
    }

    @Transactional
    public void assignSkierToPiste(long skierId, long pisteId) {
        var skier = skiers.lockById(skierId).orElseThrow(this::skierNotFound);
        skier.pisteIds.add(pisteId);
    }

    @Transactional
    public void removeSkier(long id) {
        var skier = skiers.lockById(id).orElseThrow(this::skierNotFound);
        skiers.delete(skier);
    }

    @Transactional(readOnly = true)
    public Eligibility eligibility(long id, LocalDate on) {
        var skier = skiers.findById(id).orElseThrow(this::skierNotFound);
        if (on.isBefore(skier.dateOfBirth)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date antérieure à la naissance");
        }
        return new Eligibility(true, Period.between(skier.dateOfBirth, on).getYears() < 16 ? "CHILD" : "ADULT");
    }

    private ResponseStatusException skierNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Skieur introuvable");
    }

    record Eligibility(boolean active, String ageGroup) {}
}
