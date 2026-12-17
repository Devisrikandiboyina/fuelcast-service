package org.enggis.fuelcast.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@EnableJpaAuditing
@EnableScheduling
@SpringBootApplication
@EnableTransactionManagement(order = 0)
public class FuelcastServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FuelcastServiceApplication.class, args);
    }
}
