package at.technikum.apicomparison.dto;

public record CourseDetailDto(
        Long id,
        String code,
        String title,
        String description,
        Integer ects
) {
}
