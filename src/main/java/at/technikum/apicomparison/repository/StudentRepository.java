package at.technikum.apicomparison.repository;

import at.technikum.apicomparison.domain.Student;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByMatriculationNumber(String matriculationNumber);

    /*
    Multiple students together with their courses in a single SQL query by
    using @EntityGraph to attach a LEFT JOIN on the enrollments / courses tables.
    Used both for TEST controller for singe-id case and graphQL @BatchMapping resolver to avoid the N + 1 problem
     */
    @EntityGraph(attributePaths = "courses")
    @Query("select distinct s from Student s where s.id in :ids")
    List<Student> findAllByIdInWithCourses(@Param("ids") List<Long> ids);
}