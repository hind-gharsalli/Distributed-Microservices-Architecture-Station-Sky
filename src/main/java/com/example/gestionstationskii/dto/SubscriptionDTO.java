package com.example.gestionstationskii.dto;

import com.example.gestionstationskii.entities.TypeSubscription;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Données reçues par l'API pour créer ou modifier un abonnement. */
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionDTO {
    private Long numSub;
    private LocalDate startDate;
    private LocalDate endDate;
    private Float price;
    private TypeSubscription typeSub;
}
