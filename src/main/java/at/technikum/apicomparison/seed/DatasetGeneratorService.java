package at.technikum.apicomparison.seed;

import at.technikum.apicomparison.config.SeedMode;
import at.technikum.apicomparison.domain.Course;
import at.technikum.apicomparison.domain.Student;
import at.technikum.apicomparison.repository.CourseRepository;
import at.technikum.apicomparison.repository.StudentRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import net.datafaker.Faker;

import java.text.Normalizer;
import java.util.Random;

@Service
public class DatasetGeneratorService {

    private static final Logger log = LoggerFactory.getLogger(DatasetGeneratorService.class);

    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;
    private final EntityManager entityManager;

    private final Faker faker = new Faker(new Random(42));

    public DatasetGeneratorService(
            StudentRepository studentRepository,
            CourseRepository courseRepository,
            EntityManager entityManager
    ) {
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public void generateDataset(SeedMode mode, boolean clearBeforeSeed) {
        DatasetSpec spec = DatasetSpec.fromMode(mode);

        if (clearBeforeSeed) {
            clearDatabase();
        } else if (databaseContainsData()) {
            log.info("Seed data skipped because the database already contains data.");
            return;
        }

        log.info(
                "Generating dataset: mode={}, students={}, courses={}, enrollments={}",
                mode,
                spec.studentCount(),
                spec.courseCount(),
                spec.enrollmentCount()
        );

        List<Course> courses = courseRepository.saveAll(createCourses(spec.courseCount()));
        List<Student> students = createStudents(spec.studentCount());

        assignCoursesToStudents(students, courses, spec.enrollmentCount());

        studentRepository.saveAll(students);

        studentRepository.flush();
        courseRepository.flush();

        log.info(
                "Dataset generated successfully: students={}, courses={}, enrollments={}",
                studentRepository.count(),
                courseRepository.count(),
                countEnrollments()
        );
    }

    private boolean databaseContainsData() {

        return studentRepository.count() > 0 || courseRepository.count() > 0;
    }

    private void clearDatabase() {
        log.info("Clearing database before seeding.");

        entityManager.createNativeQuery(
                "TRUNCATE TABLE enrollments, students, courses RESTART IDENTITY CASCADE"
        ).executeUpdate();

        entityManager.flush();
    }

    /*
    private List<Course> createCourses(int courseCount) {
        List<Course> courses = new ArrayList<>();

        for (int i = 1; i <= courseCount; i++) {
            String code = "C" + String.format("%03d", i);
            String title = "Course " + String.format("%03d", i);
            String description = "Synthetic course " + i + " used for REST and GraphQL benchmark scenarios.";
            int ects = 3 + (i % 4); // values between 3 and 6

            courses.add(new Course(code, title, description, ects));
        }

        return courses;
    }


    private List<Student> createStudents(int studentCount) {
        List<Student> students = new ArrayList<>();

        String[] firstNames = {
                "Anna", "Lukas", "Maria", "David", "Sophie",
                "Daniel", "Laura", "Jakob", "Nina", "Paul"
        };

        String[] lastNames = {
                "Berger", "Huber", "Wagner", "Hofer", "Gruber",
                "Bauer", "Moser", "Pichler", "Steiner", "Leitner"
        };

        for (int i = 1; i <= studentCount; i++) {
            String matriculationNumber = "S" + String.format("%06d", i);
            String firstName = firstNames[(i - 1) % firstNames.length];
            String lastName = lastNames[(i - 1) % lastNames.length] + i;
            String email = "student" + i + "@example.com";
            int semester = ((i - 1) % 6) + 1;

            students.add(new Student(
                    matriculationNumber,
                    firstName,
                    lastName,
                    email,
                    semester
            ));
        }

        return students;
    }

     */
    private List<Course> createCourses(int courseCount) {
        List<Course> courses = new ArrayList<>();

        String[] levels = {
                "Introduction to",
                "Foundations of",
                "Advanced",
                "Applied",
                "Practical",
                "Modern",
                "Principles of",
                "Selected Topics in",
                "Laboratory for",
                "Seminar in"
        };

        String[] subjects = {
                "Web Engineering",
                "Database Systems",
                "Software Engineering",
                "Data Structures and Algorithms",
                "Computer Networks",
                "IT Security",
                "Mobile Application Development",
                "Distributed Systems",
                "Cloud Computing",
                "Operating Systems",
                "Machine Learning",
                "Human-Computer Interaction",
                "Backend Development",
                "Frontend Development",
                "API Design",
                "Software Architecture",
                "Data Visualization",
                "Artificial Intelligence",
                "DevOps",
                "Information Systems"
        };

        for (int i = 1; i <= courseCount; i++) {
            String level = levels[(i - 1) % levels.length];
            String subject = subjects[(i - 1) % subjects.length];

            String code = "C" + String.format("%03d", i);
            String title = level + " " + subject;

            // We are avoiding identical titles if courseCount exceeds levels * subjects.
            if (i > levels.length * subjects.length) {
                title = title + " " + ((i - 1) / (levels.length * subjects.length) + 1);
            }

            String description = "This course covers " + subject.toLowerCase()
                    + " with a focus on practical concepts and applied examples.";

            int ects = 3 + (i % 4); // 3 to 6 ECTS

            courses.add(new Course(code, title, description, ects));
        }

        return courses;
    }

    private List<Student> createStudents(int studentCount) {
        List<Student> students = new ArrayList<>();

        for (int i = 1; i <= studentCount; i++) {
            String firstName = faker.name().firstName();
            String lastName = faker.name().lastName();

            String matriculationNumber = "S" + String.format("%06d", i);
            String email = createStudentEmail(firstName, lastName, i);
            int semester = ((i - 1) % 6) + 1;

            students.add(new Student(
                    matriculationNumber,
                    firstName,
                    lastName,
                    email,
                    semester
            ));
        }

        return students;
    }

    private String createStudentEmail(String firstName, String lastName, int index) {
        String normalizedFirstName = normalizeForEmail(firstName);
        String normalizedLastName = normalizeForEmail(lastName);

        return normalizedFirstName + "." + normalizedLastName + index + "@example.com";
    }

    private String normalizeForEmail(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-zA-Z0-9]", "")
                .toLowerCase();

        if (normalized.isBlank()) {
            return "user";
        }

        return normalized;
    }

    private void assignCoursesToStudents(List<Student> students, List<Course> courses, int enrollmentCount) {
        if (students.isEmpty() || courses.isEmpty()) {
            throw new IllegalArgumentException("Students and courses must not be empty.");
        }

        int maxPossibleEnrollments = students.size() * courses.size();

        if (enrollmentCount > maxPossibleEnrollments) {
            throw new IllegalArgumentException(
                    "Enrollment count exceeds the maximum number of unique student-course combinations."
            );
        }

        int createdEnrollments = 0;
        int round = 0;

        while (createdEnrollments < enrollmentCount) {
            for (int studentIndex = 0; studentIndex < students.size(); studentIndex++) {
                if (createdEnrollments >= enrollmentCount) {
                    break;
                }

                Student student = students.get(studentIndex);
                Course course = courses.get((studentIndex + round) % courses.size());

                if (!student.getCourses().contains(course)) {
                    student.addCourse(course);
                    createdEnrollments++;
                }
            }

            round++;
        }
    }

    private long countEnrollments() {
        Number result = (Number) entityManager
                .createNativeQuery("SELECT COUNT(*) FROM enrollments")
                .getSingleResult();

        return result.longValue();
    }

    private record DatasetSpec(int studentCount, int courseCount, int enrollmentCount) {

        static DatasetSpec fromMode(SeedMode mode) {
            return switch (mode) {
                case DEV -> new DatasetSpec(20, 10, 50);
                case BENCHMARK_SMALL -> new DatasetSpec(500, 50, 2500);
                case BENCHMARK_MEDIUM -> new DatasetSpec(5000, 200, 25000);
            };
        }
    }
}