package at.technikum.apicomparison.service;

import at.technikum.apicomparison.domain.Course;
import at.technikum.apicomparison.domain.Student;
import at.technikum.apicomparison.exception.ResourceNotFoundException;
import at.technikum.apicomparison.repository.CourseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CourseService {

    private final CourseRepository courseRepository;

    public CourseService(CourseRepository courseRepository) {

        this.courseRepository = courseRepository;
    }

    public Page<Course> getAllCourses(Pageable pageable) {

        return courseRepository.findAll(pageable);
    }

    public Course getCourseById(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Course with id " + id + " not found."
                ));
    }

    //REST use case: loads the students of a single course
    public List<Student> getStudentsOfCourse(Long courseId) {
        Map<Long, List<Student>> studentsById = getStudentsOfCourses(List.of(courseId));
        if (!studentsById.containsKey(courseId)) {
            throw new ResourceNotFoundException(
                    "Course with id " + courseId + " not found."
            );
        }
        return studentsById.get(courseId);
    }

    /*
     Batched access used by the GraphQL @BatchMapping resolver. Loads all courses
      with their students in a single SQL query and returns a map keyed by course id.
    */
    public Map<Long, List<Student>> getStudentsOfCourses(List<Long> courseIds) {
        if (courseIds.isEmpty()) {
            return Map.of();
        }

        return courseRepository.findAllByIdInWithStudents(courseIds).stream()
                .collect(Collectors.toMap(
                        Course::getId,
                        course -> course.getStudents().stream()
                                .sorted(Comparator.comparing(Student::getLastName)
                                        .thenComparing(Student::getFirstName))
                                .toList()
                ));
    }
}