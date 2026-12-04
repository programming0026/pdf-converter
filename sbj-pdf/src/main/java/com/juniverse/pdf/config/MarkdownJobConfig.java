package com.juniverse.pdf.config;

import com.juniverse.pdf.dto.MarkdownJobPropertiesDTO;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables the configuration of the background Markdown jobs and the scheduled deletion of the expired ones.
 *
 * @author Java Universe
 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(MarkdownJobPropertiesDTO.class)
public class MarkdownJobConfig {
}
