package at.technikum.apicomparison.mapper;

import at.technikum.apicomparison.domain.Student;
import at.technikum.apicomparison.dto.StudentDetailDto;
import at.technikum.apicomparison.dto.StudentListDto;

public final class StudentMapper {

    private StudentMapper() {
    }

    public static StudentListDto toListDto(Student student) {
        return new StudentListDto(
                student.getId(),
                student.getFirstName(),
                student.getLastName(),
                student.getSemester()
        );
    }

    public static StudentDetailDto toDetailDto(Student student) {
        return new StudentDetailDto(
                student.getId(),
                student.getMatriculationNumber(),
                student.getFirstName(),
                student.getLastName(),
                student.getEmail(),
                student.getSemester()
        );
    }
}