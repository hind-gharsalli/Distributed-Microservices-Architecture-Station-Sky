package com.example.gestionstationskii.services;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.example.gestionstationskii.entities.*;
import com.example.gestionstationskii.repositories.*;

import javax.transaction.Transactional;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;
@Slf4j
@AllArgsConstructor
@Service
public class RegistrationServicesImpl implements  IRegistrationServices{

    private IRegistrationRepository registrationRepository;
    private ISkierRepository skierRepository;
    private ICourseRepository courseRepository;


    @Override
    public Registration addRegistrationAndAssignToSkier(Registration registration, Long numSkier) {
        Skier skier = skierRepository.findById(numSkier).orElse(null);
        registration.setSkier(skier);
        return registrationRepository.save(registration);
    }

    @Override
    public Registration assignRegistrationToCourse(Long numRegistration, Long numCourse) {
        Registration registration = registrationRepository.findById(numRegistration).orElse(null);
        Course course = courseRepository.findById(numCourse).orElse(null);
        registration.setCourse(course);
        return registrationRepository.save(registration);
    }

    @Transactional
    @Override
    public Registration addRegistrationAndAssignToSkierAndCourse(Registration registration, Long numSkieur, Long numCours) {
        Skier skier = skierRepository.findById(numSkieur).orElse(null);
        Course course = courseRepository.findById(numCours).orElse(null);

        if (skier == null || course == null) {
            return null;
        }

        if(registrationRepository.countDistinctByNumWeekAndSkier_NumSkierAndCourse_NumCourse(registration.getNumWeek(), skier.getNumSkier(), course.getNumCourse()) >=1){
            log.info("Sorry, you're already register to this course of the week :" + registration.getNumWeek());
            return null;
        }

        int ageSkieur = Period.between(skier.getDateOfBirth(), LocalDate.now(ZoneId.systemDefault())).getYears();
        log.info("Age " + ageSkieur);

        switch (course.getTypeCourse()) {
            case INDIVIDUAL:
                log.info("add without tests");
                return assignRegistration(registration, skier, course);

            case COLLECTIVE_CHILDREN:
                return registerToCollectiveCourse(registration, skier, course, ageSkieur < 16, "Ok CHILD !",
                        "Sorry, your age doesn't allow you to register for this course ! \n Try to Register to a Collective Adult Course...");

            default:
                return registerToCollectiveCourse(registration, skier, course, ageSkieur >= 16, "Ok ADULT !",
                        "Sorry, your age doesn't allow you to register for this course ! \n Try to Register to a Collective Child Course...");
        }
    }

    // Cours collectif : l'âge doit convenir et il reste de la place (6 inscrits maximum par semaine)
    private Registration registerToCollectiveCourse(Registration registration, Skier skier, Course course,
                                                    boolean ageAllowed, String okMessage, String refusedMessage) {
        if (!ageAllowed) {
            log.info(refusedMessage);
            return registration;
        }
        log.info(okMessage);
        if (registrationRepository.countByCourseAndNumWeek(course, registration.getNumWeek()) >= 6) {
            log.info("Full Course ! Please choose another week to register !");
            return null;
        }
        log.info("Course successfully added !");
        return assignRegistration(registration, skier, course);
    }

    private Registration assignRegistration (Registration registration, Skier skier, Course course){
        registration.setSkier(skier);
        registration.setCourse(course);
        return registrationRepository.save(registration);
    }

    @Override
    public List<Integer> numWeeksCourseOfInstructorBySupport(Long numInstructor, Support support) {
        return registrationRepository.numWeeksCourseOfInstructorBySupport(numInstructor, support);
    }

}
