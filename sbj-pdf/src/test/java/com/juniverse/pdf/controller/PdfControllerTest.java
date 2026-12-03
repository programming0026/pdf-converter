package com.juniverse.pdf.controller;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.FilesDTO;
import com.juniverse.pdf.exception.GlobalExceptionHandler;
import java.io.OutputStream;
import java.util.Base64;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.service.PdfConversionService;
import com.juniverse.pdf.service.PdfEditService;
import com.juniverse.pdf.service.PdfOptimizeService;
import com.juniverse.pdf.service.PdfSecurityService;
import com.juniverse.pdf.service.PdfTextService;
import com.juniverse.pdf.service.PdfToMarkdownConverter;
import com.juniverse.pdf.service.ZipService;
import com.juniverse.pdf.enums.OcrMode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static com.juniverse.pdf.support.PdfTestSupport.png;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @author Java Universe
 */
class PdfControllerTest {

    private static final String URL = "/pdf/converter/pdf-to-markdown";

    private PdfToMarkdownConverter converter;
    private PdfEditService edit;
    private PdfTextService text;
    private PdfConversionService conversion;
    private PdfSecurityService security;
    private PdfOptimizeService optimize;
    private ZipService zip;

    /** Without advice: exceptions thrown by the controller reach the caller. */
    private MockMvc mockMvc;

    /** With {@link GlobalExceptionHandler}: exceptions become problem-detail responses. */
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        converter = mock(PdfToMarkdownConverter.class);
        edit = mock(PdfEditService.class);
        text = mock(PdfTextService.class);
        conversion = mock(PdfConversionService.class);
        security = mock(PdfSecurityService.class);
        optimize = mock(PdfOptimizeService.class);
        zip = mock(ZipService.class);
        var controller = new PdfController(edit, text, conversion, security, optimize, zip, converter);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private static MockMultipartFile pdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.UTF_8));
    }

    private static ResponseDTO<ConversionResultDTO> result(String md, int pages, List<Integer> ocr) {
        var dto = new ResponseDTO<ConversionResultDTO>();
        dto.setContent(new ConversionResultDTO(md, pages, ocr));
        return dto;
    }

    @Test
    void returnsMarkdownWithHeaders() throws Exception {
        when(converter.convert(any(), any())).thenReturn(result("# Title\n\nText", 3, List.of(2, 3)));

        mockMvc.perform(multipart(URL).file(pdf("report.pdf")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/markdown"))
                .andExpect(content().string("# Title\n\nText"))
                .andExpect(header().string("X-Page-Count", "3"))
                .andExpect(header().string("X-Ocr-Pages", "2,3"))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("report.md")));
    }

    @Test
    void emptyOcrPagesHeaderWhenNoOcrApplied() throws Exception {
        when(converter.convert(any(), any())).thenReturn(result("text", 1, List.of()));

        mockMvc.perform(multipart(URL).file(pdf("a.pdf")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Ocr-Pages", ""));
    }

    @Test
    void usesDefaultValuesWhenNoParametersSent() throws Exception {
        when(converter.convert(any(), any())).thenReturn(result("x", 1, List.of()));

        mockMvc.perform(multipart(URL).file(pdf("a.pdf"))).andExpect(status().isOk());

        ConversionOptionsDTO options = capturedOptions();
        assertFalse(options.pageSeparators());
        assertTrue(options.removePageNumbers());
        assertNull(options.ocrMode());
        assertNull(options.ocrLanguage());
    }

    @Test
    void passesParametersToConverter() throws Exception {
        when(converter.convert(any(), any())).thenReturn(result("x", 1, List.of()));

        mockMvc.perform(multipart(URL).file(pdf("a.pdf"))
                        .param("pageSeparators", "true")
                        .param("removePageNumbers", "false")
                        .param("ocr", OcrMode.ALWAYS.name())
                        .param("lang", "SPANISH", "ENGLISH"))
                .andExpect(status().isOk());

        ConversionOptionsDTO options = capturedOptions();
        assertTrue(options.pageSeparators());
        assertFalse(options.removePageNumbers());
        assertEquals(OcrMode.ALWAYS, options.ocrMode());
        assertEquals("spa+eng", options.ocrLanguage());
    }

    @Test
    void passesReceivedFileToConverter() throws Exception {
        when(converter.convert(any(), any())).thenReturn(result("x", 1, List.of()));

        mockMvc.perform(multipart(URL).file(pdf("doc.pdf"))).andExpect(status().isOk());

        ArgumentCaptor<MultipartFile> captor = ArgumentCaptor.forClass(MultipartFile.class);
        verify(converter).convert(captor.capture(), any());
        assertEquals("doc.pdf", captor.getValue().getOriginalFilename());
    }

    @Test
    void returns400WhenFileMissing() throws Exception {
        mockMvc.perform(multipart(URL)).andExpect(status().isBadRequest());
    }

    @Test
    void returns400WhenOcrModeInvalid() throws Exception {
        mockMvc.perform(multipart(URL).file(pdf("a.pdf")).param("ocr", "NO_EXISTE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void appendsMdToNameWithoutExtension() throws Exception {
        when(converter.convert(any(), any())).thenReturn(result("x", 1, List.of()));

        mockMvc.perform(multipart(URL).file(pdf("noextension")))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("noextension.md")));
    }

    @Test
    void propagatesConverterError() throws Exception {
        when(converter.convert(any(), any())).thenThrow(new IOException("Corrupt PDF"));

        Exception ex = assertThrows(Exception.class,
                () -> mockMvc.perform(multipart(URL).file(pdf("a.pdf"))));
        Throwable root = ex;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        assertEquals("Corrupt PDF", root.getMessage());
    }

    private ConversionOptionsDTO capturedOptions() throws IOException {
        ArgumentCaptor<ConversionOptionsDTO> captor = ArgumentCaptor.forClass(ConversionOptionsDTO.class);
        verify(converter).convert(any(), captor.capture());
        return captor.getValue();
    }

    // ---- text ----

    @Test
    void extractTextReturnsTheTextInTheBody() throws Exception {
        when(text.extractText(any())).thenReturn("hello");

        mvc.perform(multipart("/pdf/extract/text").file(pdf("a.pdf")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("hello"))
                .andExpect(jsonPath("$.message").value("OK"));
    }

    @Test
    void extractTextOfAPageRangePassesTheRange() throws Exception {
        when(text.extractText(any(), eq(2), eq(3))).thenReturn("pages");

        mvc.perform(multipart("/pdf/extract/text/pages").file(pdf("a.pdf")).param("start", "2").param("end", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("pages"));
    }

    @Test
    void extractTextRejectsAFileThatIsNotAPdf() throws Exception {
        var notPdf = new MockMultipartFile("file", "a.pdf", "application/pdf", "hello".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/pdf/extract/text").file(notPdf))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El archivo no es un PDF válido"));
        verify(text, never()).extractText(any());
    }

    @Test
    void extractTextRejectsAnEmptyFile() throws Exception {
        var empty = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[0]);

        mvc.perform(multipart("/pdf/extract/text").file(empty)).andExpect(status().isBadRequest());
    }

    // ---- rotate ----

    @Test
    void rotateStreamsThePdfWithTheRightHeaders() throws Exception {
        doAnswer(call -> {
            call.<OutputStream>getArgument(1).write("PDFDATA".getBytes(StandardCharsets.UTF_8));
            return null;
        }).when(edit).rotate(any(), any(), anyInt());

        mvc.perform(multipart("/pdf/rotate").file(pdf("doc.pdf")).param("angle", "DEGREE_90"))
                .andExpect(status().isOk())
                .andExpect(content().string("PDFDATA"))
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_rotate.pdf\""));
        verify(edit).rotate(any(), any(), eq(90));
    }

    @Test
    void rotatePagesPassesAngleAndRange() throws Exception {
        mvc.perform(multipart("/pdf/rotate/pages").file(pdf("doc.pdf"))
                        .param("angle", "DEGREE_180").param("start", "1").param("end", "2"))
                .andExpect(status().isOk());

        verify(edit).rotate(any(), any(), eq(180), eq(1), eq(2));
    }

    @Test
    void rotateRejectsAnUnknownAngle() throws Exception {
        mvc.perform(multipart("/pdf/rotate").file(pdf("doc.pdf")).param("angle", "DEGREE_7"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rotateRequiresTheAngle() throws Exception {
        mvc.perform(multipart("/pdf/rotate").file(pdf("doc.pdf")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.angle").value("es obligatorio"));
    }

    // ---- extract document ----

    @Test
    void extractDocumentPassesTheRangeAndNamesTheFile() throws Exception {
        mvc.perform(multipart("/pdf/extract/document/pages").file(pdf("doc.pdf")).param("start", "1").param("end", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_extract.pdf\""));

        verify(edit).extractPages(any(), any(), eq(1), eq(1));
    }

    // ---- image to pdf ----

    @Test
    void imageToPdfConvertsAValidImage() throws Exception {
        var image = new MockMultipartFile("file", "pic.png", "image/png", png(5, 5));

        mvc.perform(multipart("/pdf/converter/image-to-pdf").file(image))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"pic_converter.pdf\""));

        verify(conversion).imageToPdf(any(), any());
    }

    @Test
    void imageToPdfRejectsContentThatIsNotAnImage() throws Exception {
        var notImage = new MockMultipartFile("file", "pic.png", "image/png", "nope".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/pdf/converter/image-to-pdf").file(notImage))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El archivo no es una imagen válida"));
    }

    // ---- merge ----

    @Test
    void mergeValidatesEveryFileAndStreamsTheResult() throws Exception {
        mvc.perform(multipart("/pdf/merge/document")
                        .file(new MockMultipartFile("files", "a.pdf", "application/pdf", "%PDF-1".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("files", "b.pdf", "application/pdf", "%PDF-1".getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"files_merge.pdf\""));

        verify(edit).merge(any(), any());
    }

    @Test
    void mergeRejectsAnInvalidFile() throws Exception {
        mvc.perform(multipart("/pdf/merge/document")
                        .file(new MockMultipartFile("files", "a.pdf", "application/pdf", "%PDF-1".getBytes(StandardCharsets.UTF_8)))
                        .file(new MockMultipartFile("files", "b.pdf", "application/pdf", "nope".getBytes(StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest());

        verify(edit, never()).merge(any(), any());
    }

    // ---- split ----

    @Test
    void splitZipsTheResultingDocuments() throws Exception {
        List<FilesDTO> parts = List.of(new FilesDTO("p1.pdf", Base64.getEncoder().encodeToString(new byte[] {1})));
        when(edit.split(any(), anyLong())).thenReturn(parts);

        mvc.perform(multipart("/pdf/split/document").file(pdf("doc.pdf")).param("sizePerDocument", "2048"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_split.zip\""));

        verify(edit).split(any(), eq(2048L));
        verify(zip).zip(eq(parts), any());
    }

    // ---- compress ----

    @Test
    void compressStreamsTheCompressedPdf() throws Exception {
        mvc.perform(multipart("/pdf/compress/document").file(pdf("doc.pdf")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_compress.pdf\""));

        verify(optimize).compress(any(), any());
    }

    // ---- remove password ----

    @Test
    void removePasswordDecodesTheBase64Password() throws Exception {
        String encoded = Base64.getEncoder().encodeToString("secret".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/pdf/remove").file(pdf("doc.pdf")).param("password", encoded))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_rm_pwd.pdf\""));

        verify(security).removePassword(any(), any(), eq("secret"));
    }

    @Test
    void removePasswordRejectsAPasswordThatIsNotBase64() throws Exception {
        mvc.perform(multipart("/pdf/remove").file(pdf("doc.pdf")).param("password", "no base64!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El valor debe estar codificado en Base64"));

        verify(security, never()).removePassword(any(), any(), anyString());
    }

    // ---- pdf to image ----

    @Test
    void pdfToImageZipsTheImagesAtTheRequestedDpi() throws Exception {
        List<FilesDTO> images = List.of(new FilesDTO("i.jpg", "AQ=="));
        when(conversion.pdfToImage(any(), eq(150))).thenReturn(images);

        mvc.perform(multipart("/pdf/converter/pdf-to-image").file(pdf("doc.pdf")).param("dpi", "150"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_images.zip\""));

        verify(zip).zip(eq(images), any());
    }

    @Test
    void pdfToImageUsesTheDefaultDpi() throws Exception {
        mvc.perform(multipart("/pdf/converter/pdf-to-image").file(pdf("doc.pdf"))).andExpect(status().isOk());

        verify(conversion).pdfToImage(any(), eq(300));
    }

    // ---- watermark ----

    @Test
    void watermarkPassesTextAndAngle() throws Exception {
        mvc.perform(multipart("/pdf/watermark").file(pdf("doc.pdf"))
                        .param("angle", "DEGREE_45").param("watermark", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_watermark.pdf\""));

        verify(edit).watermark(any(), any(), eq("DRAFT"), eq(45));
    }

    // ---- errors thrown by services ----

    @Test
    void aServiceExceptionBecomesAProblemResponse() throws Exception {
        when(text.extractText(any(), anyInt(), anyInt()))
                .thenThrow(new com.juniverse.pdf.exception.ServiceException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Rango de páginas no válido"));

        mvc.perform(multipart("/pdf/extract/text/pages").file(pdf("a.pdf")).param("start", "9").param("end", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Rango de páginas no válido"));
    }

    @Test
    void missingFileIsABadRequest() throws Exception {
        mvc.perform(multipart("/pdf/compress/document")).andExpect(status().isBadRequest());
        verifyNoInteractions(optimize);
    }
}
