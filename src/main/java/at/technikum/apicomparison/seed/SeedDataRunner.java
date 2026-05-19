package at.technikum.apicomparison.seed;

import at.technikum.apicomparison.config.SeedProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class SeedDataRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataRunner.class);

    private final SeedProperties seedProperties;
    private final DatasetGeneratorService datasetGeneratorService;

    public SeedDataRunner(
            SeedProperties seedProperties,
            DatasetGeneratorService datasetGeneratorService
    ) {
        this.seedProperties = seedProperties;
        this.datasetGeneratorService = datasetGeneratorService;
    }

    //This method is executed by spring Boot at the application start
    @Override
    public void run(String... args) {
        if (!seedProperties.isEnabled()) {
            log.info("Seed data generation is disabled.");
            return;
        }

        datasetGeneratorService.generateDataset(
                seedProperties.getMode(),
                seedProperties.isClearBeforeSeed()
        );
    }
}