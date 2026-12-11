package tn.station.ski.school;

import org.springframework.data.jpa.repository.JpaRepository;

interface IInstructorRepository extends JpaRepository<Instructor, Long> {
}
