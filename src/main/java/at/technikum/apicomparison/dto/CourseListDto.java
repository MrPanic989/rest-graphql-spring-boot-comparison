package at.technikum.apicomparison.dto;

public record CourseListDto(
        Long id,
        String code,
        String title,
        Integer ects
) {
}
