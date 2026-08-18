package zw.co.clins.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on the timer and async infrastructure. Deliberately holds no bean
 * dependencies of its own: a @Configuration that injects services participates
 * in context startup early, and pulling security-dependent beans in there is a
 * reliable way to create an initialisation cycle. The tasks themselves live in
 * {@link ScheduledTasks}.
 */
@Configuration
@EnableScheduling
@EnableAsync
public class SchedulingConfig {
}
