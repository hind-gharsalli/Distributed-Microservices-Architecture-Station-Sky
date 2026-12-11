package com.example.gestionstationskii.services;

import com.example.gestionstationskii.entities.Color;
import com.example.gestionstationskii.entities.Piste;
import com.example.gestionstationskii.repositories.IPisteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Tests unitaires avec Mockito : le repository est simulé, aucune base de données
@ExtendWith(MockitoExtension.class)
class PisteServicesImplMockTest {

    @Mock
    private IPisteRepository pisteRepository;

    @InjectMocks
    private PisteServicesImpl pisteServices;

    private Piste piste;

    @BeforeEach
    void setUp() {
        piste = new Piste(1L, "Piste Rouge", Color.RED, 1200, 30, null);
    }

    @Test
    void retrieveAllPistes_returnsRepositoryContent() {
        Piste other = new Piste(2L, "Piste Verte", Color.GREEN, 800, 10, null);
        when(pisteRepository.findAll()).thenReturn(Arrays.asList(piste, other));

        List<Piste> result = pisteServices.retrieveAllPistes();

        assertEquals(2, result.size());
        verify(pisteRepository).findAll();
    }

    @Test
    void addPiste_savesAndReturnsPiste() {
        when(pisteRepository.save(piste)).thenReturn(piste);

        Piste saved = pisteServices.addPiste(piste);

        assertNotNull(saved);
        assertEquals("Piste Rouge", saved.getNamePiste());
        verify(pisteRepository).save(piste);
    }

    @Test
    void retrievePiste_returnsNullWhenNotFound() {
        when(pisteRepository.findById(99L)).thenReturn(Optional.empty());

        assertNull(pisteServices.retrievePiste(99L));
        verify(pisteRepository).findById(99L);
    }

    @Test
    void removePiste_callsDeleteById() {
        pisteServices.removePiste(1L);

        verify(pisteRepository, times(1)).deleteById(1L);
    }
}
