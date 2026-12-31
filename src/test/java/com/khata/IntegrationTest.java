package com.khata;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Put this on a test that needs the whole app and a real database.
 * It uses its own database, khata_test, so tests never touch the data in "khata".
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(TestClock.class)
@SpringBootTest(properties = {
        "app.demo.enabled=false",
        "spring.datasource.url=${TEST_DB_URL:jdbc:mysql://localhost:3306/khata_test?createDatabaseIfNotExist=true}"})
public @interface IntegrationTest {
}
