package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.dto.MarkdownJobDTO;
import com.juniverse.pdf.dto.MarkdownJobPropertiesDTO;
import com.juniverse.pdf.dto.MarkdownJobStatusDTO;
import com.juniverse.pdf.enums.JobStatus;
import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.DirectoryStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementation of {@link MarkdownJobService}. One worker thread converts the jobs one after another, which keeps
 * the memory use of the OCR bounded; the others wait in a limited queue.
 *
 * @author Java Universe
 */
@Slf4j
@Service
public class MarkdownJobServiceImpl implements MarkdownJobService {

	/** Message of a failure that is not a {@link ServiceException}, so no internal detail reaches the client. */
	private static final String GENERIC_ERROR = "No se pudo convertir el PDF";

	/** Prefix of the temporary files of the jobs. */
	private static final String TEMP_FILE_PREFIX = "pdfjob-";

	/** The converter that does the work. */
	private final PdfToMarkdownConverter converter;

	/** The limits of the jobs. */
	private final MarkdownJobPropertiesDTO properties;

	/** The jobs by identifier. */
	private final Map<String, MarkdownJobDTO> jobs = new ConcurrentHashMap<>();

	/** The limits of the heavy operations, among them the maximum number of pages. */
	private final HeavyWorkPropertiesDTO heavyWork;

	/** The single worker and its queue. */
	private final ThreadPoolExecutor executor;

	/**
	 * Creates the service and its worker.
	 *
	 * @param converter the converter that does the work
	 * @param properties the limits of the jobs
	 * @param heavyWork the limits of the heavy operations
	 */
	public MarkdownJobServiceImpl(PdfToMarkdownConverter converter, MarkdownJobPropertiesDTO properties,
			HeavyWorkPropertiesDTO heavyWork) {
		this.converter = converter;
		this.properties = properties;
		this.heavyWork = heavyWork;
		this.executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
				new LinkedBlockingQueue<>(Math.max(1, properties.maxQueued())), runnable -> {
					Thread thread = new Thread(runnable, "markdown-job");
					thread.setDaemon(true);
					return thread;
				});
	}

	/**
	 * Stores the PDF in a temporary file, checks it and queues its conversion.
	 *
	 * @param file the PDF to convert
	 * @param options the conversion options
	 * @return the identifier of the job
	 * @throws ServiceException with status 400 if the PDF is damaged, protected or too long, or 503 if the queue is
	 *         full
	 */
	@Override
	public String submit(MultipartFile file, ConversionOptionsDTO options) {
		Path pdf = store(file);
		try {
			check(pdf);
			String id = UUID.randomUUID().toString();
			MarkdownJobDTO job = new MarkdownJobDTO(id, file.getOriginalFilename(), pdf, options);
			jobs.put(id, job);
			try {
				job.setFuture(executor.submit(() -> run(job)));
			} catch (RejectedExecutionException ex) {
				jobs.remove(id);
				throw new ServiceException(HttpStatus.SERVICE_UNAVAILABLE,
						"Hay demasiadas conversiones en cola. Inténtalo más tarde.", ex);
			}
			log.info("Markdown job {} queued", id);
			return id;
		} catch (RuntimeException ex) {
			deleteQuietly(pdf);
			throw ex;
		}
	}

	/**
	 * Tells the state of a job.
	 *
	 * @param id the identifier of the job
	 * @return the state and the progress
	 * @throws ServiceException with status 404 if the job does not exist or expired
	 */
	@Override
	public MarkdownJobStatusDTO status(String id) {
		MarkdownJobDTO job = find(id);
		return new MarkdownJobStatusDTO(job.getId(), job.getStatus(), job.getProcessedPages(),
				job.getTotalPages(), job.getError());
	}

	/**
	 * Returns a finished job.
	 *
	 * @param id the identifier of the job
	 * @return the job, with the path of the Markdown file
	 * @throws ServiceException with status 404 if the job does not exist, or 409 if it is not done
	 */
	@Override
	public MarkdownJobDTO result(String id) {
		MarkdownJobDTO job = find(id);
		if (job.getStatus() != JobStatus.DONE) {
			throw new ServiceException(HttpStatus.CONFLICT, "La conversión todavía no ha terminado");
		}
		return job;
	}

	/**
	 * Cancels a job, or deletes it if it has finished, together with its files.
	 *
	 * @param id the identifier of the job
	 */
	@Override
	public void delete(String id) {
		MarkdownJobDTO job = jobs.remove(id);
		if (job == null) {
			return;
		}
		job.setCancelled(true);
		if (job.getFuture() != null) {
			job.getFuture().cancel(true);
		}
		deleteQuietly(job.getResultPath());
		if (job.getStatus() != JobStatus.RUNNING) {
			deleteQuietly(job.getPdfPath());
		}
		log.info("Markdown job {} deleted", id);
	}

	/** Deletes the jobs that finished longer ago than the configured time, with their files. */
	@Scheduled(fixedDelay = 60_000L)
	public void removeExpired() {
		Instant limit = Instant.now().minus(Duration.ofMinutes(properties.ttlMinutes()));
		jobs.values().stream()
				.filter(job -> job.getFinishedAt() != null && job.getFinishedAt().isBefore(limit))
				.forEach(job -> {
					log.info("Markdown job {} expired", job.getId());
					delete(job.getId());
				});
	}

	/**
	 * Deletes the temporary files that a previous run left behind (for example, after being killed), because no job
	 * survives a restart. It runs once, when the application starts.
	 */
	@PostConstruct
	public void removeLeftovers() {
		Path tempDir = Paths.get(System.getProperty("java.io.tmpdir"));
		try (DirectoryStream<Path> leftovers = Files.newDirectoryStream(tempDir, TEMP_FILE_PREFIX + "*")) {
			leftovers.forEach(file -> {
				log.info("Deleting leftover {}", file);
				deleteQuietly(file);
			});
		} catch (IOException ex) {
			log.warn("Could not look for leftover job files in {}", tempDir, ex);
		}
	}

	/** Stops the worker and deletes the files of the jobs when the application shuts down. */
	@PreDestroy
	public void shutdown() {
		executor.shutdownNow();
		jobs.keySet().forEach(this::delete);
	}

	/**
	 * Converts a job; runs in the worker thread.
	 *
	 * @param job the job to convert
	 */
	private void run(MarkdownJobDTO job) {
		if (job.isCancelled()) {
			return;
		}
		job.setStatus(JobStatus.RUNNING);
		try {
			ConversionResultDTO result = converter.convert(job.getPdfPath(), job.getOptions(),
					(done, total) -> {
						job.setProcessedPages(done);
						job.setTotalPages(total);
					});
			Path markdown = Files.createTempFile(TEMP_FILE_PREFIX, ".md");
			job.setResultPath(markdown);
			Files.writeString(markdown, result.markdown(), StandardCharsets.UTF_8);
			job.setOcrPages(result.ocrPages());
			job.setFinishedAt(Instant.now());
			job.setStatus(JobStatus.DONE);
			log.info("Markdown job {} done", job.getId());
		} catch (IOException | RuntimeException ex) {
			if (!job.isCancelled()) {
				log.error("Markdown job {} failed: ", job.getId(), ex);
				job.setError(ex instanceof ServiceException ? ex.getMessage() : GENERIC_ERROR);
				job.setFinishedAt(Instant.now());
				job.setStatus(JobStatus.FAILED);
			}
		} finally {
			deleteQuietly(job.getPdfPath());
			if (job.isCancelled()) {
				deleteQuietly(job.getResultPath());
			}
		}
	}

	/**
	 * Copies the upload to a temporary file, because the upload is deleted when the request ends.
	 *
	 * @param file the uploaded PDF
	 * @return the path of the copy
	 */
	private static Path store(MultipartFile file) {
		try {
			Path pdf = Files.createTempFile(TEMP_FILE_PREFIX, ".pdf");
			try (var in = file.getInputStream()) {
				Files.copy(in, pdf, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException | RuntimeException ex) {
				deleteQuietly(pdf);
				throw ex;
			}
			return pdf;
		} catch (IOException ex) {
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
					"No se pudo guardar el archivo", ex);
		}
	}

	/**
	 * Rejects at once, with a 400, a PDF that would fail anyway, so the client does not wait to find out.
	 *
	 * @param pdf the stored PDF
	 * @throws ServiceException if the PDF is damaged, protected or has too many pages
	 */
	private void check(Path pdf) {
		try (PDDocument document = PdfLoaderUtil.load(pdf)) {
			ValidatorUtil.validateDocument(document);
			ValidatorUtil.validatePageCount(document, heavyWork.maxPages());
		} catch (IOException ex) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "No se pudo leer el PDF", ex);
		}
	}

	/**
	 * Finds a job.
	 *
	 * @param id the identifier of the job
	 * @return the job
	 * @throws ServiceException with status 404 if there is no such job
	 */
	private MarkdownJobDTO find(String id) {
		MarkdownJobDTO job = jobs.get(id);
		if (job == null) {
			throw new ServiceException(HttpStatus.NOT_FOUND, "La conversión no existe o ya expiró");
		}
		return job;
	}

	/**
	 * Deletes a file, ignoring a missing path or a failure.
	 *
	 * @param path the file, or null
	 */
	private static void deleteQuietly(Path path) {
		if (path == null) {
			return;
		}
		try {
			Files.deleteIfExists(path);
		} catch (IOException ex) {
			log.warn("Could not delete {}", path, ex);
		}
	}
}
