package tn.station.ski.pistes;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class PisteServicesImpl {
    private final IPisteRepository pisteRepository;

    PisteServicesImpl(IPisteRepository pisteRepository) {
        this.pisteRepository = pisteRepository;
    }

    @Transactional(readOnly = true)
    public Page<PisteResponse> retrieveAllPistes(Pageable pageable) {
        return pisteRepository.findByArchivedFalse(pageable).map(Piste::toResponse);
    }

    @Transactional
    public PisteResponse addPiste(PisteRequest request) {
        return pisteRepository.save(request.toEntity()).toResponse();
    }

    @Transactional
    public void removePiste(long numPiste) {
        findPiste(numPiste).archive();
    }

    @Transactional(readOnly = true)
    public PisteResponse retrievePiste(long numPiste) {
        return findPiste(numPiste).toResponse();
    }

    private Piste findPiste(long numPiste) {
        return pisteRepository.findById(numPiste)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Piste introuvable"));
    }
}
