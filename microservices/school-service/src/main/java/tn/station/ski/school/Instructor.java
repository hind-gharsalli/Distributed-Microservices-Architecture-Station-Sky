package tn.station.ski.school;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import jakarta.persistence.*;

@Entity
class Instructor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long numInstructor;
    @Column(length = 120)
    String firstName;
    @Column(length = 120)
    String lastName;
    LocalDate dateOfHire;
    @OneToMany(mappedBy = "instructor")
    Set<Course> courses = new HashSet<>();

    protected Instructor() {}

    Instructor(InstructorDTO input) {
        update(input);
    }

    void update(InstructorDTO input) {
        firstName = input.firstName();
        lastName = input.lastName();
        dateOfHire = input.dateOfHire();
    }
}
