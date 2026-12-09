package gr.hua.fittrack.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Ενεργοποιεί τις εργασίες που τρέχουν μόνες τους κάθε τόσο (@Scheduled),
// όπως το ReconciliationJob.
@Configuration
@EnableScheduling
public class SchedulingConfig {
}