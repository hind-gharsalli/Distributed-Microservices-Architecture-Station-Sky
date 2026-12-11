package com.example.gestionstationskii;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Vérifie que les contrôleurs reçoivent du JSON via des DTO et le convertissent bien en entités
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RestControllersDtoTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void addPiste_mapsJsonToEntity() throws Exception {
        String json = "{\"namePiste\":\"Piste Bleue\",\"color\":\"BLUE\",\"length\":1500,\"slope\":25}";

        mockMvc.perform(post("/piste/add").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numPiste", notNullValue()))
                .andExpect(jsonPath("$.namePiste").value("Piste Bleue"))
                .andExpect(jsonPath("$.color").value("BLUE"))
                .andExpect(jsonPath("$.length").value(1500));
    }

    @Test
    void addCourse_mapsJsonToEntity() throws Exception {
        String json = "{\"level\":2,\"typeCourse\":\"INDIVIDUAL\",\"support\":\"SKI\",\"price\":150.0,\"timeSlot\":3}";

        mockMvc.perform(post("/course/add").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numCourse", notNullValue()))
                .andExpect(jsonPath("$.typeCourse").value("INDIVIDUAL"))
                .andExpect(jsonPath("$.price").value(150.0));
    }

    @Test
    void addSkier_mapsNestedSubscriptionAndComputesEndDate() throws Exception {
        String json = "{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"dateOfBirth\":\"1990-05-01\",\"city\":\"Tunis\","
                + "\"subscription\":{\"startDate\":\"2025-01-01\",\"price\":300.0,\"typeSub\":\"ANNUAL\"}}";

        mockMvc.perform(post("/skier/add").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numSkier", notNullValue()))
                .andExpect(jsonPath("$.firstName").value("Ada"))
                .andExpect(jsonPath("$.subscription.numSub", notNullValue()))
                .andExpect(jsonPath("$.subscription.typeSub").value("ANNUAL"))
                // le service calcule la fin de l'abonnement annuel : preuve que le LocalDate a été transmis
                .andExpect(jsonPath("$.subscription.endDate", notNullValue()));
    }

    @Test
    void addInstructorAndAssignToCourse_linksCourse() throws Exception {
        String courseJson = "{\"level\":1,\"typeCourse\":\"COLLECTIVE_ADULT\",\"support\":\"SNOWBOARD\",\"price\":90.0,\"timeSlot\":1}";
        String created = mockMvc.perform(post("/course/add").contentType(MediaType.APPLICATION_JSON).content(courseJson))
                .andReturn().getResponse().getContentAsString();
        long numCourse = new com.fasterxml.jackson.databind.ObjectMapper().readTree(created).get("numCourse").asLong();

        String json = "{\"firstName\":\"Bob\",\"lastName\":\"Martin\",\"dateOfHire\":\"2024-09-01\"}";

        mockMvc.perform(put("/instructor/addAndAssignToCourse/" + numCourse)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numInstructor", notNullValue()))
                .andExpect(jsonPath("$.courses[0].numCourse").value(numCourse));
    }
}
