package tn.station.ski.school;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;

interface ICourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Course c where c.numCourse = :id")
    Optional<Course> lockById(long id);

    @Query("select c.numCourse from Course c where c.instructor.numInstructor = :instructorId order by c.numCourse")
    List<Long> findIdsByInstructor(long instructorId);

    @Query("select c.numCourse from Course c where c.instructor.numInstructor = :id and c.support = :support order by c.numCourse")
    List<Long> findIdsByInstructorAndSupport(long id, Support support);
}
