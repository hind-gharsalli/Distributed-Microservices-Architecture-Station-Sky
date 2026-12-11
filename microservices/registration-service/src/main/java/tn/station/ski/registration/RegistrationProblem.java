package tn.station.ski.registration;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

class RegistrationProblem extends ErrorResponseException {
    RegistrationProblem(HttpStatus status, String code, String detail) {
        super(status, problem(status, code, detail), null);
    }

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        var result = ProblemDetail.forStatusAndDetail(status, detail);
        result.setProperty("code", code);
        return result;
    }

    static RegistrationProblem badWeek() {
        return new RegistrationProblem(HttpStatus.BAD_REQUEST, "INVALID_ISO_WEEK", "Semaine ISO attendue au format YYYY-Www");
    }
}
