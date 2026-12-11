package com.example.gestionstationskii;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Parcourt les endpoints REST de bout en bout (contrôleur -> service -> repository -> H2)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RestControllersEndpointsTest {

    private static final String PISTE = "{\"namePiste\":\"Piste Noire\",\"color\":\"BLACK\",\"length\":2000,\"slope\":40}";
    private static final String COURSE = "{\"level\":2,\"typeCourse\":\"INDIVIDUAL\",\"support\":\"SKI\",\"price\":150.0,\"timeSlot\":3}";
    private static final String SUBSCRIPTION = "{\"startDate\":\"2026-01-15\",\"price\":300.0,\"typeSub\":\"ANNUAL\"}";
    private static final String SKIER = "{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"dateOfBirth\":\"1990-05-01\","
            + "\"city\":\"Tunis\",\"subscription\":{\"startDate\":\"2026-01-15\",\"price\":300.0,\"typeSub\":\"ANNUAL\"}}";
    private static final String INSTRUCTOR = "{\"firstName\":\"Bob\",\"lastName\":\"Martin\",\"dateOfHire\":\"2024-09-01\"}";

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper mapper = new ObjectMapper();

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // Envoie la requête, vérifie le code 200 et renvoie la valeur du champ demandé (ex. l'identifiant créé)
    private long idOf(MockHttpServletRequestBuilder request, String field) throws Exception {
        String body = mockMvc.perform(request).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get(field).asLong();
    }

    @Test
    void pisteEndpoints_createReadListAndDelete() throws Exception {
        long id = idOf(json(post("/piste/add"), PISTE), "numPiste");

        mockMvc.perform(get("/piste/get/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.namePiste").value("Piste Noire"));
        mockMvc.perform(get("/piste/all")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
        mockMvc.perform(delete("/piste/delete/" + id)).andExpect(status().isOk());
        mockMvc.perform(get("/piste/get/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$").doesNotExist());
    }

    @Test
    void courseEndpoints_createUpdateReadAndList() throws Exception {
        long id = idOf(json(post("/course/add"), COURSE), "numCourse");
        String updated = "{\"numCourse\":" + id + ",\"level\":3,\"typeCourse\":\"INDIVIDUAL\","
                + "\"support\":\"SNOWBOARD\",\"price\":250.0,\"timeSlot\":2}";

        mockMvc.perform(json(put("/course/update"), updated)).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(250.0));
        mockMvc.perform(get("/course/get/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.support").value("SNOWBOARD"));
        mockMvc.perform(get("/course/all")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    void subscriptionEndpoints_createUpdateReadAndFilterByType() throws Exception {
        long id = idOf(json(post("/subscription/add"), SUBSCRIPTION), "numSub");
        String updated = "{\"numSub\":" + id + ",\"startDate\":\"2026-01-15\",\"endDate\":\"2027-01-15\","
                + "\"price\":350.0,\"typeSub\":\"ANNUAL\"}";

        mockMvc.perform(json(put("/subscription/update"), updated)).andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(350.0));
        mockMvc.perform(get("/subscription/get/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.numSub").value(id));
        mockMvc.perform(get("/subscription/all/ANNUAL")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    void instructorEndpoints_createUpdateReadAndList() throws Exception {
        long id = idOf(json(post("/instructor/add"), INSTRUCTOR), "numInstructor");
        String updated = "{\"numInstructor\":" + id + ",\"firstName\":\"Robert\",\"lastName\":\"Martin\","
                + "\"dateOfHire\":\"2024-09-01\"}";

        mockMvc.perform(json(put("/instructor/update"), updated)).andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Robert"));
        mockMvc.perform(get("/instructor/get/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.numInstructor").value(id));
        mockMvc.perform(get("/instructor/all")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    void skierEndpoints_createAssignReadFilterAndDelete() throws Exception {
        long skierId = idOf(json(post("/skier/add"), SKIER), "numSkier");
        long subId = idOf(json(post("/subscription/add"), SUBSCRIPTION), "numSub");
        long pisteId = idOf(json(post("/piste/add"), PISTE), "numPiste");

        mockMvc.perform(put("/skier/assignToSub/" + skierId + "/" + subId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.subscription.numSub").value(subId));
        // 1re affectation : le skieur n'a encore aucune piste, 2e : il en a déjà une
        mockMvc.perform(put("/skier/assignToPiste/" + skierId + "/" + pisteId)).andExpect(status().isOk());
        mockMvc.perform(put("/skier/assignToPiste/" + skierId + "/" + pisteId)).andExpect(status().isOk());

        mockMvc.perform(get("/skier/get/" + skierId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.city").value("Tunis"));
        mockMvc.perform(get("/skier/all")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
        mockMvc.perform(get("/skier/getSkiersBySubscription").param("typeSubscription", "ANNUAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
        mockMvc.perform(delete("/skier/delete/" + skierId)).andExpect(status().isOk());
    }

    @Test
    void skierAddAndAssignToCourse_linksRegistrationsToTheCourse() throws Exception {
        long courseId = idOf(json(post("/course/add"), COURSE), "numCourse");
        String skier = "{\"firstName\":\"Eve\",\"lastName\":\"Durand\",\"dateOfBirth\":\"1995-02-10\",\"city\":\"Sfax\","
                + "\"subscription\":{\"startDate\":\"2026-01-15\",\"price\":300.0,\"typeSub\":\"MONTHLY\"},"
                + "\"registrations\":[{\"numWeek\":4}]}";

        mockMvc.perform(json(post("/skier/addAndAssign/" + courseId), skier)).andExpect(status().isOk())
                .andExpect(jsonPath("$.numSkier", notNullValue()));
    }

    @Test
    void registrationEndpoints_addAssignAndListWeeks() throws Exception {
        long skierId = idOf(json(post("/skier/add"), SKIER), "numSkier");
        long courseId = idOf(json(post("/course/add"), COURSE), "numCourse");
        long instructorId = idOf(json(put("/instructor/addAndAssignToCourse/" + courseId), INSTRUCTOR),
                "numInstructor");

        long regId = idOf(json(put("/registration/addAndAssignToSkier/" + skierId), "{\"numWeek\":2}"),
                "numRegistration");
        mockMvc.perform(put("/registration/assignToCourse/" + regId + "/" + courseId))
                .andExpect(status().isOk());
        mockMvc.perform(json(put("/registration/addAndAssignToSkierAndCourse/" + skierId + "/" + courseId),
                        "{\"numWeek\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numWeek").value(5));
        mockMvc.perform(get("/registration/numWeeks/" + instructorId + "/SKI")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))));
    }
}
