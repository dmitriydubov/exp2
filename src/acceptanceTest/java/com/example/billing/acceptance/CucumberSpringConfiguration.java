package com.example.billing.acceptance;

import io.cucumber.spring.CucumberContextConfiguration;
import java.time.Clock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.convention.TestBean;

/**
 * Shared Spring Boot context for Cucumber acceptance scenarios with a service clock the scenarios control.
 */
@CucumberContextConfiguration
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class CucumberSpringConfiguration {

    @TestBean(name = "clock", enforceOverride = true)
    Clock clock;

    static Clock clock() {
        return new MutableClock();
    }
}
