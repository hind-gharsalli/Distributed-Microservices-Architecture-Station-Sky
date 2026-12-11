package tn.station.ski.skiers;

import java.net.URI;
import java.time.LocalDate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/subscriptions")
class SubscriptionRestController {
    private final SubscriptionServicesImpl subscriptions;

    SubscriptionRestController(SubscriptionServicesImpl subscriptions) {
        this.subscriptions = subscriptions;
    }

    @PostMapping
    ResponseEntity<SubscriptionResponse> addSubscription(@Valid @RequestBody SubscriptionDTO input) {
        var subscription = subscriptions.addSubscription(input);
        return ResponseEntity.created(URI.create("/api/v1/subscriptions/" + subscription.id())).body(subscription);
    }

    @GetMapping("/{id}")
    SubscriptionResponse getById(@PathVariable @Positive long id) {
        return subscriptions.retrieveSubscriptionById(id);
    }

    @PutMapping("/{id}")
    SubscriptionResponse update(@PathVariable @Positive long id, @Valid @RequestBody SubscriptionDTO input) {
        return subscriptions.updateSubscription(id, input);
    }

    @GetMapping
    PageResponse<SubscriptionResponse> getSubscriptions(@RequestParam(required = false) TypeSubscription type,
            @RequestParam(required = false) LocalDate startFrom, @RequestParam(required = false) LocalDate startTo,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(subscriptions.retrieveSubscriptions(type, startFrom, startTo,
                PageRequest.of(page, size, Sort.by("startDate", "numSub"))));
    }
}
