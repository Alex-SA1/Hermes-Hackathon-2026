package system.backend.relay.application;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class FirebaseConfig {
    @Bean("taskExecutor")
    ThreadPoolTaskExecutor signalExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(1000);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.setThreadNamePrefix("relay-signal-");
        executor.initialize();
        return executor;
    }

    @Bean
    @ConditionalOnProperty(name = "FIREBASE_SERVICE_ACCOUNT_PATH")
    FirebaseMessaging firebaseMessaging(org.springframework.core.env.Environment environment) throws IOException {
        var existing = FirebaseApp.getApps().stream()
                .filter(app -> "clem-relay".equals(app.getName())).findFirst();
        if (existing.isPresent()) return FirebaseMessaging.getInstance(existing.orElseThrow());
        String path = environment.getRequiredProperty("FIREBASE_SERVICE_ACCOUNT_PATH");
        try (var file = new FileInputStream(path)) {
            var options = FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(file)).build();
            FirebaseApp app = FirebaseApp.initializeApp(options, "clem-relay");
            return FirebaseMessaging.getInstance(app);
        }
    }
}
