package com.juniverse.pdf.controller;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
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
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        converter = mock(PdfToMarkdownConverter.class);
        var controller = new PdfController(
                mock(PdfEditService.class), mock(PdfTextService.class), mock(PdfConversionService.class),
                mock(PdfSecurityService.class), mock(PdfOptimizeService.class), mock(ZipService.class), converter);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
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
}
