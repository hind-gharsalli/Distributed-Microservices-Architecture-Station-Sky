package com.example.gestionstationskii.controllers;

import com.example.gestionstationskii.dto.CourseDTO;
import com.example.gestionstationskii.entities.Course;
import com.example.gestionstationskii.services.ICourseServices;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.web.bind.annotation.*;


import java.util.List;

@Tag(name = "\uD83D\uDCDA Course Management")
@RestController
@RequestMapping("/course")
@RequiredArgsConstructor
public class CourseRestController {

    private final ICourseServices courseServices;
    private final ModelMapper modelMapper;

    @Operation(description = "Add Course")
    @PostMapping("/add")
    public Course addCourse(@RequestBody CourseDTO courseDTO){
        return  courseServices.addCourse(modelMapper.map(courseDTO, Course.class));
    }

    @Operation(description = "Retrieve all Courses")
    @GetMapping("/all")
    public List<Course> getAllCourses(){
        return courseServices.retrieveAllCourses();
    }

    @Operation(description = "Update Course ")
    @PutMapping("/update")
    public Course updateCourse(@RequestBody CourseDTO courseDTO){
        return  courseServices.updateCourse(modelMapper.map(courseDTO, Course.class));
    }

    @Operation(description = "Retrieve Course by Id")
    @GetMapping("/get/{id-course}")
    public Course getById(@PathVariable("id-course") Long numCourse){
        return courseServices.retrieveCourse(numCourse);
    }

}
