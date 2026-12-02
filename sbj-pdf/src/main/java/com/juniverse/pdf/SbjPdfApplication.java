package com.juniverse.pdf;

import com.juniverse.pdf.dto.OcrPropertiesDTO;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * @author Java Universe
 */
@SpringBootApplication
@EnableConfigurationProperties(OcrPropertiesDTO.class)
public class SbjPdfApplication {

	/**
	 * Application entry point.
	 *
	 * @param args the command-line arguments
	 */
	public static void main(String[] args) {
		SpringApplication.run(SbjPdfApplication.class, args);
	}

}
