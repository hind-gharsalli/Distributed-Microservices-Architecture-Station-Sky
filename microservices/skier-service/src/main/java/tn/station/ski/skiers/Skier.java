package tn.station.ski.skiers;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import jakarta.persistence.*;

@Entity
class Skier {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long numSkier;
    @Column(length = 120)
    String firstName;
    @Column(length = 120)
    String lastName;
    LocalDate dateOfBirth;
    @Column(length = 120)
    String city;

    @OneToOne(cascade = {CascadeType.PERSIST, CascadeType.REMOVE})
    @JoinColumn(name = "subscription_id", unique = true)
    Subscription subscription;

    @ElementCollection
    @CollectionTable(name = "skier_piste", joinColumns = @JoinColumn(name = "skier_id"))
    @Column(name = "piste_id", nullable = false)
    Set<Long> pisteIds = new HashSet<>();

    protected Skier() {}

    Skier(SkierDTO input) {
        firstName = input.firstName();
        lastName = input.lastName();
        dateOfBirth = input.dateOfBirth();
        city = input.city();
        subscription = Subscription.create(input.subscription());
    }
}
