package tn.station.ski.registration;

import org.springframework.http.HttpStatus;

final class RegistrationRules {
    private RegistrationRules() {}

    static int capacity(String type, String ageGroup) {
        if ("INDIVIDUAL".equals(type)) return Integer.MAX_VALUE;
        boolean children = "COLLECTIVE_CHILDREN".equals(type);
        if (!children && !"COLLECTIVE_ADULT".equals(type)) {
            throw new RegistrationProblem(HttpStatus.SERVICE_UNAVAILABLE, "COURSE_POLICY_UNAVAILABLE", "Catégorie de cours non reconnue");
        }
        if (children ? !"CHILD".equals(ageGroup) : !"ADULT".equals(ageGroup)) {
            throw new RegistrationProblem(HttpStatus.UNPROCESSABLE_ENTITY, "AGE_INELIGIBLE", "Le groupe d’âge ne correspond pas au cours");
        }
        return 6;
    }
}
