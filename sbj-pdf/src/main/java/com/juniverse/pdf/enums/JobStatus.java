package com.juniverse.pdf.enums;

/**
 * State of a background conversion job.
 *
 * @author Java Universe
 */
public enum JobStatus {

	/** Waiting for the worker to be free. */
	QUEUED,

	/** Being converted. */
	RUNNING,

	/** Finished; the result can be downloaded. */
	DONE,

	/** Stopped by an error. */
	FAILED
}
