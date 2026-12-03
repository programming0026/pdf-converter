package com.juniverse.pdf;

import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.boot.SpringApplication;

/**
 * Tests of {@link SbjPdfApplication}.
 *
 * @author Java Universe
 */
class SbjPdfApplicationTest {

    @Test
    void mainDelegatesToSpringApplication() {
        String[] args = {"--server.port=0"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            SbjPdfApplication.main(args);

            spring.verify(() -> SpringApplication.run(SbjPdfApplication.class, args));
        }
    }
}
