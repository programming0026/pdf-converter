package com.juniverse.pdf.dto;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the limit of simultaneous heavy operations (prefix {@code heavywork} in application.properties).
 * Rendering, OCR, compression, splitting and watermarking keep whole documents and images in memory, so only a few
 * of them should run at the same time.
 *
 * @param enabled              whether the limit is applied
 * @param maxConcurrent        number of heavy operations that can run at the same time
 * @param queueTimeoutSeconds  seconds a request waits for a free slot before being rejected with 503
 * @param maxPages             maximum number of pages of a PDF that is rendered page by page (images and OCR)
 *
 * @author Java Universe
 */
@ConfigurationProperties("heavywork")
public record HeavyWorkPropertiesDTO(
		@DefaultValue("true") boolean enabled,
		@DefaultValue("2") int maxConcurrent,
		@DefaultValue("10") int queueTimeoutSeconds,
		@DefaultValue("500") int maxPages) {
}
