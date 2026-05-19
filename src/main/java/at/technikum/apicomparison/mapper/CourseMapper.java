package at.technikum.apicomparison.mapper;

import at.technikum.apicomparison.domain.Course;
import at.technikum.apicomparison.dto.CourseDetailDto;
import at.technikum.apicomparison.dto.CourseListDto;

public final class CourseMapper {

    private CourseMapper() {
    }

    public static CourseListDto toListDto(Course course) {
        return new CourseListDto(
                course.getId(),
                course.getCode(),
                course.getTitle(),
                course.getEcts()
        );
    }

    public static CourseDetailDto toDetailDto(Course course) {
        return new CourseDetailDto(
                course.getId(),
                course.getCode(),
                course.getTitle(),
                course.getDescription(),
                course.getEcts()
        );
    }
}