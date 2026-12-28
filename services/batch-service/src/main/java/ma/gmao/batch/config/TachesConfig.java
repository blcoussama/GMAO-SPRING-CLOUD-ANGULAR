package ma.gmao.batch.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** Le calcul tourne en arrière-plan : la demande de l'administrateur reçoit sa réponse tout de suite. */
@Configuration
public class TachesConfig {

    @Bean
    Executor executeurCalcul() {
        return new SimpleAsyncTaskExecutor("calcul-mensuel-");
    }

    @Bean
    TaskScheduler planificateur() {
        ThreadPoolTaskScheduler planificateur = new ThreadPoolTaskScheduler();
        planificateur.setThreadNamePrefix("planification-");
        return planificateur;
    }
}
