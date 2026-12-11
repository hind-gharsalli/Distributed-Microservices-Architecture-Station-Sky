package com.example.gestionstationskii;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LegacyRoutesContractTest {
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;

    @Test
    void preservesAllStationSkiVerbsAndPaths() {
        Set<String> actual = new HashSet<>();
        mapping.getHandlerMethods().forEach((request, handler) -> {
            if (handler.getBeanType().getPackage().getName().equals("com.example.gestionstationskii.controllers")) {
                request.getMethodsCondition().getMethods().forEach(method ->
                        request.getPatternValues().forEach(path -> actual.add(method.name() + " " + path)));
            }
        });

        assertThat(actual).containsExactlyInAnyOrderElementsOf(Arrays.asList(
                "POST /course/add", "GET /course/all", "PUT /course/update", "GET /course/get/{id-course}",
                "POST /instructor/add", "PUT /instructor/addAndAssignToCourse/{numCourse}",
                "GET /instructor/all", "PUT /instructor/update", "GET /instructor/get/{id-instructor}",
                "POST /piste/add", "GET /piste/all", "GET /piste/get/{id-piste}", "DELETE /piste/delete/{id-piste}",
                "PUT /registration/addAndAssignToSkier/{numSkieur}", "PUT /registration/assignToCourse/{numRegis}/{numSkieur}",
                "PUT /registration/addAndAssignToSkierAndCourse/{numSkieur}/{numCourse}",
                "GET /registration/numWeeks/{numInstructor}/{support}",
                "POST /subscription/add", "GET /subscription/get/{id-subscription}", "GET /subscription/all/{typeSub}",
                "PUT /subscription/update", "GET /subscription/all/{date1}/{date2}",
                "POST /skier/add", "POST /skier/addAndAssign/{numCourse}", "PUT /skier/assignToSub/{numSkier}/{numSub}",
                "PUT /skier/assignToPiste/{numSkier}/{numPiste}", "GET /skier/getSkiersBySubscription",
                "GET /skier/get/{id-skier}", "DELETE /skier/delete/{id-skier}", "GET /skier/all"));
    }
}
