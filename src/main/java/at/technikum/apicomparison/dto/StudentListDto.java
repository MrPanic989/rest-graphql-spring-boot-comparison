package at.technikum.apicomparison.dto;

public record StudentListDto(
        Long id,
        String firstName,
        String lastName,
        Integer semester
) {
}
