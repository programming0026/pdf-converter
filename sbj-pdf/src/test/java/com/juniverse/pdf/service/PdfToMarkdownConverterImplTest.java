package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.corruptPdf;
import static com.juniverse.pdf.utils.PdfTestUtil.encrypt;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfUpload;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithLines;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.juniverse.pdf.dto.PdfLineDTO;
import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.dto.OcrPropertiesDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import com.juniverse.pdf.enums.OcrMode;
import com.juniverse.pdf.exception.ServiceException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests of {@link PdfToMarkdownConverterImpl}.
 *
 * @author Java Universe
 */
class PdfToMarkdownConverterImplTest {

    private static final String OCR_TEXT = "Recognized by OCR";

    private OcrEngine ocrEngine;
    private PdfToMarkdownConverterImpl converter;

    @BeforeEach
    void setUp() {
        ocrEngine = mock(OcrEngine.class);
        when(ocrEngine.recognize(any(BufferedImage.class), anyInt(), any(), anyInt()))
                .thenAnswer(call -> List.of(new TextLineDTO(OCR_TEXT, 12f, false, call.getArgument(1), true)));
        var properties = new OcrPropertiesDTO(OcrMode.AUTO, "./tessdata", "spa+eng", 72, 20, 30f);
        converter = new PdfToMarkdownConverterImpl(ocrEngine, properties, new MarkdownRendererImpl(),
                new HeavyWorkPropertiesDTO(true, 2, 10, 3));
    }

    private static ConversionOptionsDTO options(OcrMode mode) {
        return new ConversionOptionsDTO(false, true, mode, "eng");
    }

    private static byte[] textAndBlankPage() throws IOException {
        return pdfWithLines(
                new PdfLineDTO[] {PdfLineDTO.body("This page has more than twenty characters of digital text", 700)},
                new PdfLineDTO[0]);
    }

    @Test
    void rejectsDocumentsWithMoreThanTheMaximumNumberOfPages() throws IOException {
        var upload = pdfUpload(pdf(4));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> converter.convert(upload, options(OcrMode.AUTO)));

        assertEquals(400, ex.getStatusCode().value());
        assertTrue(ex.getMessage().contains("4 páginas"));
        assertTrue(ex.getMessage().contains("3"));
        verify(ocrEngine, never()).recognize(any(BufferedImage.class), anyInt(), any(), anyInt());
    }

    @Test
    void acceptsDocumentsWithExactlyTheMaximumNumberOfPages() throws IOException {
        assertEquals(3, converter.convert(pdfUpload(pdf(3)), options(OcrMode.NEVER)).getContent().pageCount());
    }

    @Test
    void withoutModeAndLanguageUsesTheServerDefaults() throws IOException {
        var withoutOptions = new ConversionOptionsDTO(false, true, null, null);

        ResponseDTO<ConversionResultDTO> response = converter.convert(pdfUpload(textAndBlankPage()), withoutOptions);

        assertEquals(List.of(2), response.getContent().ocrPages(), "the default mode is AUTO");
        verify(ocrEngine).recognize(any(BufferedImage.class), eq(2), eq("spa+eng"), anyInt());
    }

    @Test
    void autoModeUsesDigitalTextAndOcrOnlyForPagesWithoutText() throws IOException {
        ResponseDTO<ConversionResultDTO> response =
                converter.convert(pdfUpload(textAndBlankPage()), options(OcrMode.AUTO));

        ConversionResultDTO result = response.getContent();
        assertEquals(2, result.pageCount());
        assertEquals(List.of(2), result.ocrPages());
        assertTrue(result.markdown().contains("This page has more than twenty characters"));
        assertTrue(result.markdown().contains(OCR_TEXT));
        verify(ocrEngine, times(1)).recognize(any(), eq(2), eq("eng"), eq(72));
    }

    @Test
   void neverModeSkipsOcrEvenWhenAPageIsBlank() throws IOException {
        ConversionResultDTO result =
                converter.convert(pdfUpload(textAndBlankPage()), options(OcrMode.NEVER)).getContent();

        assertTrue(result.ocrPages().isEmpty());
        verify(ocrEngine, never()).recognize(any(), anyInt(), any(), anyInt());
    }

    @Test
    void alwaysModeRunsOcrOnEveryPage() throws IOException {
        ConversionResultDTO result =
                converter.convert(pdfUpload(textAndBlankPage()), options(OcrMode.ALWAYS)).getContent();

        assertEquals(List.of(1, 2), result.ocrPages());
		assertFalse(result.markdown().contains("digital text"));
        verify(ocrEngine, times(2)).recognize(any(), anyInt(), any(), anyInt());
    }

    @Test
    void interruptedThreadAbortsTheConversion() throws IOException {
        byte[] pdf = textAndBlankPage();
        Thread.currentThread().interrupt();
        try {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> converter.convert(pdfUpload(pdf), options(OcrMode.NEVER)));
            assertTrue(ex.getMessage().contains("página 1"));
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void documentThatForbidsExtractionIsRejected() throws IOException {
        AccessPermission permission = new AccessPermission();
        permission.setCanExtractContent(false);
        byte[] locked = encrypt(textAndBlankPage(), "owner", "", permission);

        assertThrows(ServiceException.class, () -> converter.convert(pdfUpload(locked), options(OcrMode.AUTO)));
    }

    @Test
    void convertsAFileAndReportsTheProgressOfEachPage(@TempDir Path dir) throws IOException {
        Path file = Files.write(dir.resolve("a.pdf"), pdf(3));
        List<String> progress = new ArrayList<>();

        ConversionResultDTO result = converter.convert(file, options(OcrMode.NEVER),
                (done, total) -> progress.add(done + "/" + total));

        assertEquals(3, result.pageCount());
        assertEquals(List.of("0/3", "1/3", "2/3", "3/3"), progress);
    }

    @Test
    void aFileWithTooManyPagesOrDamagedIsRejected(@TempDir Path dir) throws IOException {
        Path long4 = Files.write(dir.resolve("long.pdf"), pdf(4));
        Path corrupt = Files.write(dir.resolve("corrupt.pdf"), corruptPdf());

        assertThrows(ServiceException.class, () -> converter.convert(long4, options(OcrMode.NEVER), (d, t) -> { }));
        assertThrows(ServiceException.class,
                () -> converter.convert(corrupt, options(OcrMode.NEVER), (d, t) -> { }));
    }

    @Test
    void unreadablePdfIsABadRequest() {
        assertThrows(ServiceException.class, () -> converter.convert(pdfUpload(corruptPdf()), options(OcrMode.AUTO)));
    }
}
