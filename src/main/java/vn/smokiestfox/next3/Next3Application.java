package vn.smokiestfox.next3;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class Next3Application {
    public static void main(String[] args) {
        SpringApplication.run(Next3Application.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
