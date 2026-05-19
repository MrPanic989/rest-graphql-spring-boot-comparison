package at.technikum.apicomparison.repository;

import at.technikum.apicomparison.domain.Course;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {
    Optional<Course> findByCode(String code);

    @EntityGraph(attributePaths = "students")
    @Query("select distinct c from Course c where c.id in :ids")
    List<Course> findAllByIdInWithStudents(@Param("ids") List<Long> ids);
}