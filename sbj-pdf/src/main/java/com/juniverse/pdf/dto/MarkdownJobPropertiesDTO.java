package com.juniverse.pdf.dto;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the background PDF to Markdown jobs (prefix {@code markdownjob}). Only one job runs at a time,
 * because the OCR needs a lot of memory.
 *
 * @param maxQueued  maximum number of jobs waiting for the worker; more are rejected with 503
 * @param ttlMinutes minutes a finished job and its result are kept before they are deleted
 *
 * @author Java Universe
 */
@ConfigurationProperties("markdownjob")
public record MarkdownJobPropertiesDTO(
		@DefaultValue("5") int maxQueued,
		@DefaultValue("30") int ttlMinutes) {
}
