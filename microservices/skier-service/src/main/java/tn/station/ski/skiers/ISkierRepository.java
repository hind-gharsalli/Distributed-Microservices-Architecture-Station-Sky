package tn.station.ski.skiers;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

interface ISkierRepository extends JpaRepository<Skier, Long> {
    Page<Skier> findBySubscription_TypeSub(TypeSubscription type, Pageable pageable);

    boolean existsBySubscription_NumSubAndNumSkierNot(long subscriptionId, long skierId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Skier s where s.numSkier = :id")
    Optional<Skier> lockById(long id);
}
