package tn.station.ski.school;

import java.math.BigDecimal;
import jakarta.persistence.*;

@Entity
class Course {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long numCourse;
    int level;
    @Enumerated(EnumType.STRING)
    @Column(length = 24)
    TypeCourse typeCourse;
    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    Support support;
    @Column(precision = 12, scale = 2)
    BigDecimal price;
    int timeSlot;
    @ManyToOne
    @JoinColumn(name = "instructor_id")
    Instructor instructor;

    protected Course() {}

    Course(CourseDTO input) {
        update(input);
    }

    void update(CourseDTO input) {
        level = input.level();
        typeCourse = input.typeCourse();
        support = input.support();
        price = input.price();
        timeSlot = input.timeSlot();
    }
}
