package at.technikum.apicomparison.controller;

import at.technikum.apicomparison.dto.CourseDetailDto;
import at.technikum.apicomparison.dto.CourseListDto;
import at.technikum.apicomparison.dto.StudentListDto;
import at.technikum.apicomparison.mapper.CourseMapper;
import at.technikum.apicomparison.mapper.StudentMapper;
import at.technikum.apicomparison.service.CourseService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/courses")
public class CourseRestController {

    private final CourseService courseService;

    public CourseRestController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<CourseListDto> getCourses(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PageRequest pageRequest = createPageRequest(page, size);

        return courseService.getAllCourses(pageRequest)
                .getContent()
                .stream()
                .map(CourseMapper::toListDto)
                .toList();
    }

    @GetMapping("/{id}")
    public CourseDetailDto getCourseById(@PathVariable Long id) {
        return CourseMapper.toDetailDto(courseService.getCourseById(id));
    }

    @GetMapping("/{id}/students")
    public List<StudentListDto> getStudentsOfCourse(@PathVariable Long id) {
        return courseService.getStudentsOfCourse(id)
                .stream()
                .map(StudentMapper::toListDto)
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