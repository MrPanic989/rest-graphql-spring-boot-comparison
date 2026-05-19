package at.technikum.apicomparison.controller;

import at.technikum.apicomparison.domain.Course;
import at.technikum.apicomparison.domain.Student;
import at.technikum.apicomparison.service.CourseService;
import at.technikum.apicomparison.service.StudentService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class GraphQLController {

    private final StudentService studentService;
    private final CourseService courseService;

    public GraphQLController(StudentService studentService, CourseService courseService) {
        this.studentService = studentService;
        this.courseService = courseService;
    }

    @QueryMapping
    public List<Student> students(@Argument Integer page, @Argument Integer size) {
        PageRequest pageRequest = createPageRequest(page, size);

        return studentService.getAllStudents(pageRequest).getContent();
    }

    @QueryMapping
    public Student student(@Argument Long id) {

        return studentService.getStudentById(id);
    }

    @QueryMapping
    public List<Course> courses(@Argument Integer page, @Argument Integer size) {
        PageRequest pageRequest = createPageRequest(page, size);

        return courseService.getAllCourses(pageRequest).getContent();
    }

    @QueryMapping
    public Course course(@Argument Long id) {

        return courseService.getCourseById(id);
    }

    /*
    This was my initial implementation. I realized very soon that this approach
    can cause the N + 1 problem and also double DB Roundtrips

    @SchemaMapping(typeName = "Student", field = "courses")
    public List<Course> studentCourses(Student student) {
        return studentService.getCoursesOfStudent(student.getId());
    }

    @SchemaMapping(typeName = "Course", field = "students")
    public List<Student> courseStudents(Course course) {
        return courseService.getStudentsOfCourse(course.getId());
    }

     */

    /*
    @BatchMapping resolves the issue with N + 1. The service issues a singe QSL query that loads
    every needed student together with all its courses (LEFT JOIN via @EntityGraph)
     */
    @BatchMapping(typeName = "Student", field = "courses")
    public Map<Student, List<Course>> coursesForStudents(List<Student> students) {
        List<Long> studentIds = students.stream()
                .map(Student::getId)
                .distinct()
                .toList();

        Map<Long, List<Course>> coursesByStudentId =
                studentService.getCoursesOfStudents(studentIds);

        return students.stream()
                .collect(Collectors.toMap(
                        student -> student,
                        student -> coursesByStudentId.getOrDefault(student.getId(), List.of())
                ));
    }

    @BatchMapping(typeName = "Course", field = "students")
    public Map<Course, List<Student>> studentsForCourses(List<Course> courses) {
        List<Long> courseIds = courses.stream()
                .map(Course::getId)
                .distinct()
                .toList();

        Map<Long, List<Student>> studentsByCourseId = courseService.getStudentsOfCourses(courseIds);

        return courses.stream()
                .collect(Collectors.toMap(
                        course -> course,
                        course -> studentsByCourseId.getOrDefault(course.getId(), List.of())
                ));
    }

    private PageRequest createPageRequest(Integer page, Integer size) {
        int pageValue = page == null ? 0 : page;
        int sizeValue = size == null ? 20 : size;

        if (pageValue < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page index must not be negative.");
        }

        if (sizeValue < 1 || sizeValue > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 500.");
        }

        return PageRequest.of(pageValue, sizeValue, Sort.by("id").ascending());
    }
}