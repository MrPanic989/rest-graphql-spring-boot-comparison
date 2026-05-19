package at.technikum.apicomparison.dto;

public record StudentDetailDto(
        Long id,
        String matriculationNumber,
        String firstName,
        String lastName,
        String email,
        Integer semester
) {
}
