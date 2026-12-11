package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Color;
import com.example.gestionstationskii.entities.Piste;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

// Tests d'intégration sans Mockito : vrai service + vrai repository sur H2 en mémoire
@SpringBootTest
@Transactional
class PisteServicesImplTest {

    @Autowired
    private IPisteServices pisteServices;

    private Piste newPiste(String name) {
        return new Piste(null, name, Color.BLUE, 1500, 25, null);
    }

    @Test
    void addPiste_generatesId() {
        Piste saved = pisteServices.addPiste(newPiste("Piste Bleue"));

        assertNotNull(saved.getNumPiste());
    }

    @Test
    void retrievePiste_returnsSavedPiste() {
        Piste saved = pisteServices.addPiste(newPiste("Piste Noire"));

        Piste found = pisteServices.retrievePiste(saved.getNumPiste());

        assertNotNull(found);
        assertEquals("Piste Noire", found.getNamePiste());
        assertEquals(Color.BLUE, found.getColor());
    }

    @Test
    void retrieveAllPistes_containsAddedPistes() {
        int before = pisteServices.retrieveAllPistes().size();
        pisteServices.addPiste(newPiste("A"));
        pisteServices.addPiste(newPiste("B"));

        assertEquals(before + 2, pisteServices.retrieveAllPistes().size());
    }

    @Test
    void removePiste_deletesPiste() {
        Piste saved = pisteServices.addPiste(newPiste("A supprimer"));

        pisteServices.removePiste(saved.getNumPiste());

        assertNull(pisteServices.retrievePiste(saved.getNumPiste()));
    }
}
