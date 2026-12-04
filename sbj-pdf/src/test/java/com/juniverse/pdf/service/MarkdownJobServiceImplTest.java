package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.corruptPdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfUpload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.dto.MarkdownJobDTO;
import com.juniverse.pdf.dto.MarkdownJobPropertiesDTO;
import com.juniverse.pdf.enums.JobStatus;
import com.juniverse.pdf.exception.ServiceException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link MarkdownJobServiceImpl}.
 *
 * @author Java Universe
 */
class MarkdownJobServiceImplTest {

    private static final ConversionOptionsDTO OPTIONS = new ConversionOptionsDTO(false, true, null, null);
    private static final long WAIT_SECONDS = 5;

    private final PdfToMarkdownConverter converter = mock(PdfToMarkdownConverter.class);
    private MarkdownJobServiceImpl service;

    private void startService(int maxQueued, int ttlMinutes) {
        service = new MarkdownJobServiceImpl(converter, new MarkdownJobPropertiesDTO(maxQueued, ttlMinutes),
                new HeavyWorkPropertiesDTO(true, 2, 10, 3));
    }

    @AfterEach
    void tearDown() {
        if (service != null) {
            service.shutdown();
        }
    }

    @SuppressWarnings("unchecked")
    private void converterReturns(String markdown) {
        doAnswer(call -> {
            ((BiConsumer<Integer, Integer>) call.getArgument(2)).accept(2, 2);
            return new ConversionResultDTO(markdown, 2, List.of(2));
        }).when(converter).convert(any(Path.class), any(), any());
    }

    private void awaitStatus(String id, JobStatus expected) throws InterruptedException {
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (service.status(id).status() != expected) {
            assertTrue(System.nanoTime() < limit, "Timeout waiting for " + expected);
            Thread.sleep(20);
        }
    }

    @Test
    void convertsInTheBackgroundAndKeepsTheResultInAFile() throws Exception {
        startService(2, 30);
        converterReturns("# Title");

        String id = service.submit(pdfUpload(pdf(2)), OPTIONS);
        awaitStatus(id, JobStatus.DONE);

        var status = service.status(id);
        assertEquals(2, status.processedPages());
        assertEquals(2, status.totalPages());
        MarkdownJobDTO job = service.result(id);
        assertEquals("# Title", Files.readString(job.getResultPath(), StandardCharsets.UTF_8));
        assertEquals(List.of(2), job.getOcrPages());
        assertFalse(Files.exists(job.getPdfPath()), "the uploaded PDF is deleted once converted");
    }

    @Test
    void deletingAJobRemovesItsResultFile() throws Exception {
        startService(2, 30);
        converterReturns("md");
        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);
        awaitStatus(id, JobStatus.DONE);
        Path result = service.result(id).getResultPath();

        service.delete(id);

        assertFalse(Files.exists(result));
        assertEquals(404, assertThrows(ServiceException.class, () -> service.status(id)).getStatusCode().value());
        service.delete(id);
    }

    @Test
    void aFailureIsReportedWithItsMessage() throws Exception {
        startService(2, 30);
        doAnswer(call -> {
            throw new ServiceException(org.springframework.http.HttpStatus.BAD_REQUEST, "PDF dañado");
        }).when(converter).convert(any(Path.class), any(), any());

        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);
        awaitStatus(id, JobStatus.FAILED);

        assertEquals("PDF dañado", service.status(id).error());
    }

    @Test
    void anUnexpectedErrorGetsAGenericMessage() throws Exception {
        startService(2, 30);
        doAnswer(call -> {
            throw new IllegalStateException("internal detail");
        }).when(converter).convert(any(Path.class), any(), any());

        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);
        awaitStatus(id, JobStatus.FAILED);

        assertEquals("No se pudo convertir el PDF", service.status(id).error());
    }

    @Test
    void resultIsNotAvailableBeforeTheJobIsDone() throws Exception {
        startService(2, 30);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(call -> {
            release.await();
            return new ConversionResultDTO("md", 1, List.of());
        }).when(converter).convert(any(Path.class), any(), any());
        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);

        assertEquals(409, assertThrows(ServiceException.class, () -> service.result(id)).getStatusCode().value());
        assertEquals(404, assertThrows(ServiceException.class, () -> service.result("nope")).getStatusCode()
                .value());
        release.countDown();
        awaitStatus(id, JobStatus.DONE);
    }

    @Test
    void rejectsADamagedOrTooLongPdfAtOnce() {
        startService(2, 30);

        assertEquals(400, assertThrows(ServiceException.class,
                () -> service.submit(pdfUpload(corruptPdf()), OPTIONS)).getStatusCode().value());
        assertEquals(400, assertThrows(ServiceException.class,
                () -> service.submit(pdfUpload(pdf(4)), OPTIONS)).getStatusCode().value());
    }

    @Test
    void rejectsJobsWhenTheQueueIsFull() throws Exception {
        startService(1, 30);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(call -> {
            release.await();
            return new ConversionResultDTO("md", 1, List.of());
        }).when(converter).convert(any(Path.class), any(), any());
        String running = service.submit(pdfUpload(pdf(1)), OPTIONS);
        awaitStatus(running, JobStatus.RUNNING);
        service.submit(pdfUpload(pdf(1)), OPTIONS);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.submit(pdfUpload(pdf(1)), OPTIONS));

        assertEquals(503, ex.getStatusCode().value());
        release.countDown();
    }

    @Test
    void cancellingARunningJobInterruptsIt() throws Exception {
        startService(2, 30);
        CountDownLatch started = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        CountDownLatch finished = new CountDownLatch(1);
        doAnswer(call -> {
            started.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException ex) {
                interrupted.set(true);
                throw new ServiceException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "stopped");
            } finally {
                finished.countDown();
            }
            return null;
        }).when(converter).convert(any(Path.class), any(), any());
        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);
        assertTrue(started.await(WAIT_SECONDS, TimeUnit.SECONDS));

        service.delete(id);

        assertTrue(finished.await(WAIT_SECONDS, TimeUnit.SECONDS));
        assertTrue(interrupted.get());
        assertEquals(404, assertThrows(ServiceException.class, () -> service.status(id)).getStatusCode().value());
    }

    @Test
    void expiredJobsAreDeletedWithTheirFiles() throws Exception {
        startService(2, 0);
        converterReturns("md");
        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);
        awaitStatus(id, JobStatus.DONE);
        Path result = service.result(id).getResultPath();
        Thread.sleep(5);

        service.removeExpired();

        assertFalse(Files.exists(result));
        assertEquals(404, assertThrows(ServiceException.class, () -> service.status(id)).getStatusCode().value());
    }

    @Test
    void startingTheServiceDeletesTheFilesOfAPreviousRun() throws Exception {
        startService(2, 30);
        Path pdfLeftover = Files.createTempFile("pdfjob-", ".pdf");
        Path markdownLeftover = Files.createTempFile("pdfjob-", ".md");
        Path unrelated = Files.createTempFile("other-", ".pdf");

        try {
            service.removeLeftovers();

            assertFalse(Files.exists(pdfLeftover));
            assertFalse(Files.exists(markdownLeftover));
            assertTrue(Files.exists(unrelated), "files that are not from the jobs are left alone");
        } finally {
            Files.deleteIfExists(unrelated);
        }
    }

    @Test
    void unfinishedJobsDoNotExpire() throws Exception {
        startService(2, 0);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(call -> {
            release.await();
            return new ConversionResultDTO("md", 1, List.of());
        }).when(converter).convert(any(Path.class), any(), any());
        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);

        service.removeExpired();

        assertNull(service.status(id).error());
        release.countDown();
    }

    @Test
    void storesTheUploadBeforeTheRequestEnds() throws IOException {
        startService(2, 30);
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(call -> {
            release.await();
            return new ConversionResultDTO("md", 1, List.of());
        }).when(converter).convert(any(Path.class), any(), any());

        String id = service.submit(pdfUpload(pdf(1)), OPTIONS);

        assertEquals(id, service.status(id).id());
        release.countDown();
    }
}
