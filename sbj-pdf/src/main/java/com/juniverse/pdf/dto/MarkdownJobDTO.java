package com.juniverse.pdf.dto;

import com.juniverse.pdf.enums.JobStatus;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Future;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * Internal state of a background PDF to Markdown job. The PDF and the result live in files, so the job only keeps
 * their paths. The worker thread writes the fields and the request threads read them.
 *
 * @author Java Universe
 */
@Getter
@RequiredArgsConstructor
public class MarkdownJobDTO {

	/** Identifier of the job. */
	private final String id;

	/** Name of the uploaded file, used to name the download. */
	private final String originalName;

	/** The uploaded PDF. */
	private final Path pdfPath;

	/** The conversion options. */
	private final ConversionOptionsDTO options;

	/** Current state. */
	@Setter
	private volatile JobStatus status = JobStatus.QUEUED;

	/** Pages already converted. */
	@Setter
	private volatile int processedPages;

	/** Pages of the document, zero while it is not known. */
	@Setter
	private volatile int totalPages;

	/** The reason of the failure. */
	@Setter
	private volatile String error;

	/** The Markdown file, once the job is done. */
	@Setter
	private volatile Path resultPath;

	/** Pages that needed OCR. */
	@Setter
	private volatile List<Integer> ocrPages = List.of();

	/** When the job reached a final state. */
	@Setter
	private volatile Instant finishedAt;

	/** Whether the client cancelled the job. */
	@Setter
	private volatile boolean cancelled;

	/** The task in the worker, used to cancel it. */
	@Setter
	private volatile Future<?> future;
}
