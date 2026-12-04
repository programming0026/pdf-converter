package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.MarkdownJobDTO;
import com.juniverse.pdf.dto.MarkdownJobStatusDTO;
import org.springframework.web.multipart.MultipartFile;

/**
 * Converts PDFs into Markdown in the background, so a long OCR does not keep a request open. The PDF and the result
 * are kept in temporary files, not in memory.
 *
 * @author Java Universe
 */
public interface MarkdownJobService {

	/**
	 * Stores the PDF and queues its conversion.
	 *
	 * @param file the PDF to convert
	 * @param options the conversion options
	 * @return the identifier of the job
	 * @throws com.juniverse.pdf.exception.ServiceException with status 400 if the PDF cannot be converted, or 503
	 *         if too many jobs are waiting
	 */
	String submit(MultipartFile file, ConversionOptionsDTO options);

	/**
	 * Tells the state of a job.
	 *
	 * @param id the identifier of the job
	 * @return the state and the progress
	 * @throws com.juniverse.pdf.exception.ServiceException with status 404 if the job does not exist or expired
	 */
	MarkdownJobStatusDTO status(String id);

	/**
	 * Returns a finished job, so its result can be sent.
	 *
	 * @param id the identifier of the job
	 * @return the job, with the path of the Markdown file
	 * @throws com.juniverse.pdf.exception.ServiceException with status 404 if the job does not exist, or 409 if it
	 *         is not done
	 */
	MarkdownJobDTO result(String id);

	/**
	 * Cancels a job, or deletes it if it has finished, together with its files. Unknown jobs are ignored.
	 *
	 * @param id the identifier of the job
	 */
	void delete(String id);
}
