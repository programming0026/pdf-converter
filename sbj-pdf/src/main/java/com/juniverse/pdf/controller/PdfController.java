package com.juniverse.pdf.controller;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.MarkdownJobDTO;
import com.juniverse.pdf.dto.MarkdownJobStatusDTO;
import com.juniverse.pdf.dto.MultipartFilesRequestDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.service.MarkdownJobService;
import com.juniverse.pdf.service.PdfConversionService;
import com.juniverse.pdf.service.PdfEditService;
import com.juniverse.pdf.service.PdfOptimizeService;
import com.juniverse.pdf.service.PdfSecurityService;
import com.juniverse.pdf.service.PdfTextService;
import com.juniverse.pdf.service.PdfToMarkdownConverter;
import com.juniverse.pdf.enums.Angles;
import com.juniverse.pdf.utils.FileToolsUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import com.juniverse.pdf.enums.OcrLanguage;
import com.juniverse.pdf.enums.OcrMode;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 *
 * @author Java Universe
 */
@RestController
@RequestMapping("/pdf")
@Slf4j
@RequiredArgsConstructor
public class PdfController {

    /** Path of the background Markdown conversions. */
    private static final String JOBS_PATH = "/converter/pdf-to-markdown/jobs";

    /** Edits PDFs (rotate, extract, merge, split, watermark). */
    private final PdfEditService pdfEditService;

    /** Extracts the text of PDFs. */
    private final PdfTextService pdfTextService;

    /** Converts between PDFs and images. */
    private final PdfConversionService pdfConversionService;

    /** Removes the protection of PDFs. */
    private final PdfSecurityService pdfSecurityService;

    /** Compresses PDFs. */
    private final PdfOptimizeService pdfOptimizeService;

    /** Converts PDFs into Markdown. */
    private final PdfToMarkdownConverter pdfToMarkdownService;

    /** Converts PDFs into Markdown in the background. */
    private final MarkdownJobService markdownJobService;

    /**
     * Extracts the text of the whole PDF.
     *
     * @param file the PDF to read
     * @return the extracted text wrapped in a response
     */
    @PostMapping(path = "/extract/text", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ResponseDTO<String>> extractText(@RequestParam(name = "file") MultipartFile file) {
        ValidatorUtil.validatePdf(file);
        log.info("Type-ExtractText: {}", file.getContentType());
        ResponseDTO<String> response = new ResponseDTO<>();
        String text = pdfTextService.extractText(file);
        response.setContent(text);
        response.setMessage(HttpStatus.OK.getReasonPhrase());
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    /**
     * Extracts the text of a page range of the PDF.
     *
     * @param file the PDF to read
     * @param startPage first page to read (1-based)
     * @param endPage last page to read (inclusive)
     * @return the extracted text wrapped in a response
     */
    @PostMapping(path = "/extract/text/pages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ResponseDTO<String>> extractText(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "start") @NotNull
            @Min(value = 1, message = "start debe ser al menos 1") Integer startPage,
            @RequestParam(name = "end") @NotNull @Min(value = 1, message = "end debe ser al menos 1") Integer endPage) {
        ValidatorUtil.validatePdf(file);
        log.info("Type-ExtractText: {}", file.getContentType());
        ResponseDTO<String> response = new ResponseDTO<>();
        String text = pdfTextService.extractText(file, startPage, endPage);
        response.setContent(text);
        response.setMessage(HttpStatus.OK.getReasonPhrase());
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    /**
     * Rotates every page of the PDF and streams the result.
     *
     * @param file the PDF to rotate
     * @param angle the rotation angle
     * @param response the HTTP response the new PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/rotate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void rotate(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "angle") Angles angle,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type-Rotate: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_rotate.pdf"));
        pdfEditService.rotate(file, response.getOutputStream(), angle.getDegree());
    }

    /**
     * Rotates a page range of the PDF and streams the result.
     *
     * @param file the PDF to rotate
     * @param angle the rotation angle
     * @param startPage first page to rotate (1-based)
     * @param endPage last page to rotate (inclusive)
     * @param response the HTTP response the new PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/rotate/pages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void rotate(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "angle") Angles angle,
            @RequestParam(name = "start") @NotNull
            @Min(value = 1, message = "start debe ser al menos 1") Integer startPage,
            @RequestParam(name = "end") @NotNull
            @Min(value = 1, message = "end debe ser al menos 1") Integer endPage,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type-Rotate: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_rotate.pdf"));
        pdfEditService.rotate(file, response.getOutputStream(), angle.getDegree(), startPage, endPage);
    }

    /**
     * Extracts a page range into a new PDF and streams it.
     *
     * @param file the source PDF
     * @param startPage first page to extract (1-based)
     * @param endPage last page to extract (inclusive)
     * @param response the HTTP response the new PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/extract/document/pages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void extractDocument(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "start") @NotNull
            @Min(value = 1, message = "start debe ser al menos 1") Integer startPage,
            @RequestParam(name = "end") @NotNull
            @Min(value = 1, message = "end debe ser al menos 1") Integer endPage,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type-ExtractDocument: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_extract.pdf"));
        pdfEditService.extractPages(file, response.getOutputStream(), startPage, endPage);
    }

    /**
     * Converts an image into a PDF and streams it.
     *
     * @param file the image to convert
     * @param response the HTTP response the PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/converter/image-to-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void converterImageToPdf(@RequestParam(name = "file") MultipartFile file,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validateImageFile(file);
        log.info("Type-converterImageToPdf: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_converter.pdf"));
        pdfConversionService.imageToPdf(file, response.getOutputStream());
    }

    /**
     * Merges several PDF files into one and streams the result.
     *
     * @param files the PDF files to merge, at least two
     * @param response the HTTP response the merged PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/merge/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void merge(
            @Parameter(in = ParameterIn.DEFAULT, schema = @Schema(implementation = MultipartFilesRequestDTO.class))
            @RequestPart(name = "files", required = false)
            @NotNull(message = "los archivos son obligatorios")
            @Size(min = 2, message = "se necesitan al menos dos archivos para combinar") MultipartFile[] files,
            HttpServletResponse response) throws IOException {
        for (MultipartFile pdf : files) {
            ValidatorUtil.validatePdf(pdf);
        }
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, FileToolsUtil.attachment("files", "_merge.pdf"));
        pdfEditService.merge(files, response.getOutputStream());
    }

    /**
     * Splits a PDF into documents that do not exceed a maximum size and streams them as a ZIP.
     *
     * @param file the PDF to split
     * @param size the maximum size of each document in bytes
     * @param response the HTTP response the ZIP is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/split/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE})
    public void split(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "sizePerDocument", defaultValue = "1048576")
            @Min(value = 1, message = "sizePerDocument debe ser al menos 1 byte") Integer size,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type-split: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_split.zip"));
        pdfEditService.split(file, size, response.getOutputStream());
    }

    /**
     * Compresses a PDF and streams the result.
     *
     * @param file the PDF to compress
     * @param response the HTTP response the compressed PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/compress/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void compress(@RequestParam(name = "file") MultipartFile file,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type-compress: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_compress.pdf"));
        pdfOptimizeService.compress(file, response.getOutputStream());
    }

    /**
     * Removes the password of a PDF and streams the unprotected copy.
     *
     * @param file the protected PDF
     * @param password the current password, encoded in Base64
     * @param response the HTTP response the PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/remove", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void removePwd(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "password") @NotBlank(message = "la contraseña no puede estar vacía") String password,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        String plainPassword = ValidatorUtil.decodeBase64(password);
        log.info("Type-remove: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_rm_pwd.pdf"));
        pdfSecurityService.removePassword(file, response.getOutputStream(), plainPassword);
    }

    /**
     * Converts every PDF page into an image and streams them as a ZIP.
     *
     * @param file the PDF to convert
     * @param dpi the resolution of the images
     * @param response the HTTP response the ZIP is written to
     * @throws IOException if the PDF cannot be read or the response cannot be written
     */
    @PostMapping(path = "/converter/pdf-to-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE})
    public void converterPdfToImage(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "dpi", defaultValue = "300")
            @Min(value = 72, message = "dpi debe ser al menos 72")
            @Max(value = 600, message = "dpi debe ser como máximo 600") Integer dpi,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_images.zip"));
        pdfConversionService.pdfToImage(file, dpi, response.getOutputStream());
    }
    
    
    /**
     * Writes a text watermark on every page and streams the result.
     *
     * @param file the PDF to mark
     * @param angle the angle of the text
     * @param watermarkText the text to write
     * @param response the HTTP response the PDF is written to
     * @throws IOException if the response stream cannot be written
     */
    @PostMapping(path = "/watermark", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = {MediaType.APPLICATION_PDF_VALUE})
    public void watermark(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "angle") Angles angle,
            @RequestParam(name = "watermark", defaultValue = "")
            @NotBlank(message = "el texto de la marca de agua no puede estar vacío") String watermarkText,
            HttpServletResponse response) throws IOException {
        ValidatorUtil.validatePdf(file);
        log.info("Type-watermark: {}", file.getContentType());
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(file.getOriginalFilename(), "_watermark.pdf"));
        pdfEditService.watermark(file, response.getOutputStream(), watermarkText, angle.getDegree());
    }

    /**
     * Converts a PDF into Markdown, using OCR for pages without digital text.
     *
     * @param file the PDF to convert
     * @param pageSeparators whether to insert {@code ---} between pages
     * @param removePageNumbers whether to drop standalone page numbers
     * @param ocr the OCR mode, or {@code null} to use the server default
     * @param lang the OCR languages, or {@code null} to use the server default
     * @return the Markdown file with page count and OCR pages in the headers
     * @throws IOException if the PDF cannot be read
     */
    @PostMapping(value = "/converter/pdf-to-markdown", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = "text/markdown")
    public ResponseEntity<String> converterPdfToMarkdown(
            @Parameter(description = "PDF to convert") @RequestPart("file") MultipartFile file,
            @Parameter(description = "Insert --- between pages")
            @RequestParam(defaultValue = "false") boolean pageSeparators,
            @Parameter(description = "Remove standalone page numbers")
            @RequestParam(defaultValue = "true") boolean removePageNumbers,
            @Parameter(description = "OCR mode; if omitted, the one configured on the server")
            @RequestParam(required = false) OcrMode ocr,
            @Parameter(description = "OCR languages (SPANISH, ENGLISH); repeat the parameter or separate with "
                    + "commas to use several. If omitted, the one configured on the server")
            @RequestParam(required = false) List<OcrLanguage> lang) throws IOException {

        ValidatorUtil.validatePdf(file);
        var options = new ConversionOptionsDTO(
                pageSeparators, removePageNumbers, ocr, OcrLanguage.toTesseractCode(lang));
        ResponseDTO<ConversionResultDTO> result = pdfToMarkdownService.convert(file, options);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        FileToolsUtil.attachment(file.getOriginalFilename(), ".md"))
                .header("X-Page-Count", String.valueOf(result.getContent().pageCount()))
                .header("X-Ocr-Pages", result.getContent().ocrPages().stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(",")))
                .body(result.getContent().markdown());
    }

    /**
     * Queues the conversion of a PDF.
     *
     * @param file the PDF to convert
     * @param pageSeparators whether to insert {@code ---} between pages
     * @param removePageNumbers whether to drop standalone page numbers
     * @param ocr the OCR mode, or {@code null} to use the server default
     * @param lang the OCR languages, or {@code null} to use the server default
     * @return 202 with the identifier of the job
     */
    @PostMapping(path = JOBS_PATH, consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> submitMarkdownJob(
            @Parameter(description = "PDF to convert") @RequestPart("file") MultipartFile file,
            @Parameter(description = "Insert --- between pages")
            @RequestParam(defaultValue = "false") boolean pageSeparators,
            @Parameter(description = "Remove standalone page numbers")
            @RequestParam(defaultValue = "true") boolean removePageNumbers,
            @Parameter(description = "OCR mode; if omitted, the one configured on the server")
            @RequestParam(required = false) OcrMode ocr,
            @Parameter(description = "OCR languages (SPANISH, ENGLISH); if omitted, the configured one")
            @RequestParam(required = false) List<OcrLanguage> lang) {
        ValidatorUtil.validatePdf(file);
        var options = new ConversionOptionsDTO(
                pageSeparators, removePageNumbers, ocr, OcrLanguage.toTesseractCode(lang));
        String id = markdownJobService.submit(file, options);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("jobId", id));
    }

    /**
     * Tells the state and the progress of a job.
     *
     * @param id the identifier of the job
     * @return the state of the job
     */
    @GetMapping(path = JOBS_PATH + "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MarkdownJobStatusDTO markdownJobStatus(@PathVariable String id) {
        return markdownJobService.status(id);
    }

    /**
     * Sends the Markdown of a finished job and deletes the job.
     *
     * @param id the identifier of the job
     * @param response the response the file is written to
     * @throws IOException if the result cannot be read or written
     */
    @GetMapping(path = JOBS_PATH + "/{id}/result", produces = "text/markdown")
    public void markdownJobResult(@PathVariable String id, HttpServletResponse response) throws IOException {
        MarkdownJobDTO job = markdownJobService.result(id);
        response.setContentType(new MediaType("text", "markdown", StandardCharsets.UTF_8).toString());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                FileToolsUtil.attachment(job.getOriginalName(), ".md"));
        response.setHeader("X-Page-Count", String.valueOf(job.getTotalPages()));
        response.setHeader("X-Ocr-Pages", job.getOcrPages().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",")));
        response.setContentLengthLong(Files.size(job.getResultPath()));
        Files.copy(job.getResultPath(), response.getOutputStream());
        markdownJobService.delete(id);
    }

    /**
     * Cancels a job, or discards its result.
     *
     * @param id the identifier of the job
     * @return 204
     */
    @DeleteMapping(JOBS_PATH + "/{id}")
    public ResponseEntity<Void> deleteMarkdownJob(@PathVariable String id) {
        markdownJobService.delete(id);
        return ResponseEntity.noContent().build();
    }

}
