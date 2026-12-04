package com.juniverse.pdf.dto;

import com.juniverse.pdf.enums.JobStatus;

/**
 * What a client sees of a background job.
 *
 * @param id             identifier of the job
 * @param status         current state
 * @param processedPages pages already converted
 * @param totalPages     pages of the document, or zero while it is not known
 * @param error          the reason of the failure, only when the state is {@link JobStatus#FAILED}
 *
 * @author Java Universe
 */
public record MarkdownJobStatusDTO(String id, JobStatus status, int processedPages, int totalPages, String error) {
}
