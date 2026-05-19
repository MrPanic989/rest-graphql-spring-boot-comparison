package at.technikum.apicomparison.controller;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
Used during benchmarking to measure how many SQL statements REST and GraphQL execute per scenario.
It exposes the hibernate build-in Statistics object.
Workflow:
    1. POST /admin/stats/reset to clear all counters
    2. JMeter executes the REST or GraphQL scenario
    3. GET /admin/stats reads the resulting counters
 */
@RestController
@RequestMapping("/admin/stats")
public class BenchmarkStatsController {

    private final EntityManagerFactory entityManagerFactory;

    public BenchmarkStatsController(EntityManagerFactory entityManagerFactory) {
        this.entityManagerFactory = entityManagerFactory;
    }

    @GetMapping
    public StatsResponse getStats() {
        Statistics stats = unwrapStatistics();
        return new StatsResponse(
                stats.getPrepareStatementCount(),
                stats.getQueryExecutionCount(),
                stats.getEntityLoadCount(),
                stats.getCollectionLoadCount()
        );
    }

    @PostMapping("/reset")
    public StatsResponse resetStats() {
        Statistics stats = unwrapStatistics();
        stats.clear();
        return getStats();
    }

    private Statistics unwrapStatistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    /*The snapshot of hibernate counters relevant for the benchmark:
    prepareStatementCount -> total nuber of JDBC prepared statements issued. This is the most direct representation of DB queries
                            and the primary metric reported in my thesis.
    queryExecutionCount ->  number of criteria queries executed
    entityLoadCount -> total number of entity instaneces loaded
    collectionLoadCount -> total number of collection loaded, which is relevant for nested-retrieval behavior
     */
    public record StatsResponse(
            long prepareStatementCount,
            long queryExecutionCount,
            long entityLoadCount,
            long collectionLoadCount
    ) {}
}