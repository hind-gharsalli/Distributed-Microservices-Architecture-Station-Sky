package tn.station.ski.pistes;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface IPisteRepository extends JpaRepository<Piste, Long> {
    Page<Piste> findByArchivedFalse(Pageable pageable);
}
