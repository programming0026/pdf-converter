package com.juniverse.pdf.integration;

import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.juniverse.pdf.filters.RateLimitFilter;
import com.juniverse.pdf.filters.TraceFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.CorsFilter;

/**
 * Integration tests of the rate limit configured in application.properties, with a tiny bucket so it is easy to
 * exhaust.
 *
 * @author Java Universe
 */
@SpringBootTest(properties = {"ratelimit.burst=2", "ratelimit.requests-per-minute=1"})
class RateLimitIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TraceFilter traceFilter;

    @Autowired
    private FilterRegistrationBean<CorsFilter> corsRegistration;

    @Autowired
    private FilterRegistrationBean<RateLimitFilter> rateLimitRegistration;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(traceFilter, corsRegistration.getFilter())
                .addFilter(rateLimitRegistration.getFilter(), "/pdf/*")
                .build();
    }

    private static RequestBuilder extractText() {
        return multipart("/pdf/extract/text")
                .file(new MockMultipartFile("file", "doc.pdf", "application/pdf", pdfBytes()))
                .header("Origin", "http://localhost:5173")
                .with(request -> {
                    request.setRemoteAddr("10.9.9.9");
                    return request;
                });
    }

    private static byte[] pdfBytes() {
        try {
            return pdf(1);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Test
    void theThirdRequestInARowIsRejectedWithACorsAwareProblemResponse() throws Exception {
        mvc.perform(extractText()).andExpect(status().isOk());
        mvc.perform(extractText()).andExpect(status().isOk());

        mvc.perform(extractText())
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().exists("X-Trace-Id"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.trace").isNotEmpty());
    }

    @Test
    void healthChecksAreNeverThrottled() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(get("/management/health")).andExpect(status().isOk());
        }
    }
}
