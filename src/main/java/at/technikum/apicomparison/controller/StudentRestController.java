package at.technikum.apicomparison.controller;

import at.technikum.apicomparison.dto.CourseListDto;
import at.technikum.apicomparison.dto.StudentDetailDto;
import at.technikum.apicomparison.dto.StudentListDto;
import at.technikum.apicomparison.mapper.CourseMapper;
import at.technikum.apicomparison.mapper.StudentMapper;
import at.technikum.apicomparison.service.StudentService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/students")
public class StudentRestController {

    private final StudentService studentService;

    public StudentRestController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentListDto> getStudents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = createPageRequest(page, size);

        return studentService.getAllStudents(pageRequest)
                .getContent()
                .stream()
                .map(StudentMapper::toListDto)
                .toList();
    }

    @GetMapping("/{id}")
    public StudentDetailDto getStudentById(@PathVariable Long id) {

        return StudentMapper.toDetailDto(studentService.getStudentById(id));
    }

    @GetMapping("/{id}/courses")
    public List<CourseListDto> getCoursesOfStudent(@PathVariable Long id) {
        return studentService.getCoursesOfStudent(id)
                .stream()
                .map(CourseMapper::toListDto)
                .toList();
    }

    private PageRequest createPageRequest(int page, int size) {
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page index must not be negative.");
        }

        if (size < 1 || size > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 500.");
        }

        return PageRequest.of(page, size, Sort.by("id").ascending());
    }
}