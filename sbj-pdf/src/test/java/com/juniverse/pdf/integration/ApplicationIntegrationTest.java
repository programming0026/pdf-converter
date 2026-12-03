package com.juniverse.pdf.integration;

import static com.juniverse.pdf.utils.PdfTestUtil.corruptPdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.juniverse.pdf.controller.PdfController;
import com.juniverse.pdf.exception.GlobalExceptionHandler;
import com.juniverse.pdf.filters.TraceFilter;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.CorsFilter;

/**
 * Integration tests that start the whole Spring context (controllers, real services, filters, handlers, springdoc and
 * actuator) and call the API like a client would. They catch wiring and library-compatibility problems that unit tests
 * with mocks cannot see, such as an incompatible springdoc version.
 *
 * @author Java Universe
 */
@SpringBootTest
class ApplicationIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TraceFilter traceFilter;

    @Autowired
    private FilterRegistrationBean<CorsFilter> corsRegistration;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(traceFilter, corsRegistration.getFilter()).build();
    }

    private static MockMultipartFile pdfFile(String part, String name, byte[] bytes) {
        return new MockMultipartFile(part, name, "application/pdf", bytes);
    }

    @Test
    void contextExposesTheMainBeans() {
        assertNotNull(context.getBean(PdfController.class));
        assertNotNull(context.getBean(GlobalExceptionHandler.class));
    }

    @Test
    void healthEndpointReportsUp() throws Exception {
        mvc.perform(get("/management/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void openApiDocumentIsGeneratedWithEveryEndpoint() throws Exception {
        MvcResult result = mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("sbj-pdf"))
                .andExpect(jsonPath("$.info.contact.name").value("Java Universe"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        for (String path : new String[] {
            "/pdf/extract/text", "/pdf/extract/text/pages", "/pdf/rotate", "/pdf/rotate/pages",
            "/pdf/extract/document/pages", "/pdf/converter/image-to-pdf", "/pdf/merge/document",
            "/pdf/split/document", "/pdf/compress/document", "/pdf/remove", "/pdf/converter/pdf-to-image",
            "/pdf/watermark", "/pdf/converter/pdf-to-markdown"}) {
            assertTrue(body.contains("\"" + path + "\""), "OpenAPI is missing " + path);
        }
    }

    @Test
    void extractsTheTextOfARealPdf() throws Exception {
        mvc.perform(multipart("/pdf/extract/text").file(pdfFile("file", "doc.pdf", pdf(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value(org.hamcrest.Matchers.containsString("Page 2")))
                .andExpect(jsonPath("$.message").value("OK"));
    }

    @Test
    void rotatesARealPdf() throws Exception {
        MvcResult result = mvc.perform(multipart("/pdf/rotate").file(pdfFile("file", "doc.pdf", pdf(2)))
                        .param("angle", "DEGREE_90"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"doc_rotate.pdf\""))
                .andReturn();

        try (PDDocument rotated = Loader.loadPDF(result.getResponse().getContentAsByteArray())) {
            assertEquals(2, rotated.getNumberOfPages());
            assertEquals(90, rotated.getPage(0).getRotation());
        }
    }

    @Test
    void mergesTwoRealPdfs() throws Exception {
        MvcResult result = mvc.perform(multipart("/pdf/merge/document")
                        .file(pdfFile("files", "a.pdf", pdf(1)))
                        .file(pdfFile("files", "b.pdf", pdf(2))))
                .andExpect(status().isOk())
                .andReturn();

        try (PDDocument merged = Loader.loadPDF(result.getResponse().getContentAsByteArray())) {
            assertEquals(3, merged.getNumberOfPages());
        }
    }

    @Test
    void convertsARealPdfToMarkdownWithoutOcr() throws Exception {
        mvc.perform(multipart("/pdf/converter/pdf-to-markdown").file(pdfFile("file", "doc.pdf", pdf(2)))
                        .param("ocr", "NEVER"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Page-Count", "2"))
                .andExpect(header().string("X-Ocr-Pages", ""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Page 1")));
    }

    @Test
    void aDamagedPdfIsReportedAsABadRequest() throws Exception {
        mvc.perform(multipart("/pdf/rotate").file(pdfFile("file", "bad.pdf", corruptPdf()))
                        .param("angle", "DEGREE_90"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.message").value("No se pudo leer el PDF; el archivo está dañado"));
    }

    @Test
    void anInvalidPageRangeIsReportedAfterTheResponseHeadersAreSet() throws Exception {
        mvc.perform(multipart("/pdf/rotate/pages").file(pdfFile("file", "doc.pdf", pdf(1)))
                        .param("angle", "DEGREE_90").param("start", "5").param("end", "9"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.message").value("Rango de páginas no válido"));
    }

    @Test
    void methodNotAllowedKeepsItsStatus() throws Exception {
        mvc.perform(get("/pdf/extract/text"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void unsupportedMediaTypeKeepsItsStatus() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/pdf/extract/text")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void parameterValidationIsAppliedByTheRealController() throws Exception {
        mvc.perform(multipart("/pdf/converter/pdf-to-image").file(pdfFile("file", "doc.pdf", pdf(1)))
                        .param("dpi", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dpi").value("dpi debe ser al menos 72"));
    }

    @Test
    void mergeWithoutFilesIsABadRequest() throws Exception {
        mvc.perform(multipart("/pdf/merge/document").param("x", "1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void everyResponseCarriesATraceId() throws Exception {
        mvc.perform(get("/management/health"))
                .andExpect(header().exists("X-Trace-Id"));
        mvc.perform(get("/management/health").header("X-Trace-Id", "my-trace-1"))
                .andExpect(header().string("X-Trace-Id", "my-trace-1"));
    }

    @Test
    void corsExposesTheHeadersTheFrontendNeeds() throws Exception {
        mvc.perform(multipart("/pdf/rotate").file(pdfFile("file", "doc.pdf", pdf(1)))
                        .param("angle", "DEGREE_90")
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Access-Control-Allow-Origin"))
                .andExpect(header().string("Access-Control-Expose-Headers",
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("Content-Disposition"),
                                org.hamcrest.Matchers.containsString("X-Trace-Id"))));
    }

    @Test
    void corsPreflightAllowsPostAndRejectsOtherMethods() throws Exception {
        mvc.perform(options("/pdf/rotate")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Methods",
                        org.hamcrest.Matchers.containsString("POST")));

        mvc.perform(options("/pdf/rotate")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aNotAllowedOriginIsRejectedByCors() throws Exception {
        mvc.perform(multipart("/pdf/rotate").file(pdfFile("file", "doc.pdf", pdf(1)))
                        .param("angle", "DEGREE_90")
                        .header("Origin", "https://evil.example"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void errorBodiesHaveASingleStatusField() throws Exception {
        String body = mvc.perform(multipart("/pdf/rotate").file(pdfFile("file", "bad.pdf", corruptPdf()))
                        .param("angle", "DEGREE_90"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();

        assertEquals(1, body.split("\"status\":", -1).length - 1, body);
    }
}
