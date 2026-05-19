package at.technikum.apicomparison.service;

import at.technikum.apicomparison.domain.Course;
import at.technikum.apicomparison.domain.Student;
import at.technikum.apicomparison.exception.ResourceNotFoundException;
import at.technikum.apicomparison.repository.StudentRepository;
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
public class StudentService {

    private final StudentRepository studentRepository;

    public StudentService(StudentRepository studentRepository) {

        this.studentRepository = studentRepository;
    }

    public Page<Student> getAllStudents(Pageable pageable) {

        return studentRepository.findAll(pageable);
    }

    public Student getStudentById(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Student with id " + id + " not found."
                ));
    }

    /*
    REST use case: loads the courses of a single student
     */
    public List<Course> getCoursesOfStudent(Long studentId) {
        Map<Long, List<Course>> coursesById = getCoursesOfStudents(List.of(studentId));
        if (!coursesById.containsKey(studentId)) {
            throw new ResourceNotFoundException(
                    "Student with id " + studentId + " not found."
            );
        }
        return coursesById.get(studentId);
    }

    //Batched access used by the GraphQL resolver.
    public Map<Long, List<Course>> getCoursesOfStudents(List<Long> studentIds) {
        if (studentIds.isEmpty()) {
            return Map.of();
        }

        return studentRepository.findAllByIdInWithCourses(studentIds).stream()
                .collect(Collectors.toMap(
                        Student::getId,
                        student -> student.getCourses().stream()
                                .sorted(Comparator.comparing(Course::getCode))
                                .toList()
                ));
    }
}