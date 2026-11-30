package com.juniverse.pdf.controller;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.FilesDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.service.PdfConversionService;
import com.juniverse.pdf.service.PdfEditService;
import com.juniverse.pdf.service.PdfOptimizeService;
import com.juniverse.pdf.service.PdfSecurityService;
import com.juniverse.pdf.service.PdfTextService;
import com.juniverse.pdf.service.PdfToMarkdownConverter;
import com.juniverse.pdf.service.ZipService;
import com.juniverse.pdf.tools.Angles;
import com.juniverse.pdf.tools.FileTools;
import com.juniverse.pdf.tools.OcrMode;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 *
 * @author Java Universe
 */
@CrossOrigin(exposedHeaders = "Content-Disposition")
@RestController
@RequestMapping("/pdf")
@Slf4j
@RequiredArgsConstructor
public class PdfController {

    private final PdfEditService pdfEditService;
    private final PdfTextService pdfTextService;
    private final PdfConversionService pdfConversionService;
    private final PdfSecurityService pdfSecurityService;
    private final PdfOptimizeService pdfOptimizeService;
    private final ZipService zipService;
    private final PdfToMarkdownConverter pdfToMarkdownService;

    @PostMapping(path = "/extract/text", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ResponseDTO<String>> extractText(@RequestParam(name = "file") MultipartFile file) {
        log.info("Type: {}", file.getContentType());
        ResponseDTO<String> response = new ResponseDTO<>();
        String text = pdfTextService.extractText(file);
        response.setContent(text);
        response.setMessage(HttpStatus.OK.getReasonPhrase());
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @PostMapping(path = "/extract/text/pages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<ResponseDTO<String>> extractText(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "start") Integer startPage,
            @RequestParam(name = "end") Integer endPage) {
        log.info("Type: {}", file.getContentType());
        ResponseDTO<String> response = new ResponseDTO<>();
        String text = pdfTextService.extractText(file, startPage, endPage);
        response.setContent(text);
        response.setMessage(HttpStatus.OK.getReasonPhrase());
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @PostMapping(path = "/rotate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void rotate(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "angle") Angles angle,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_rotate.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfEditService.rotate(file, response.getOutputStream(), angle.getDegree());
    }

    @PostMapping(path = "/rotate/pages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void rotate(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "angle") Angles angle,
            @RequestParam(name = "start") Integer startPage,
            @RequestParam(name = "end") Integer endPage,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_rotate.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfEditService.rotate(file, response.getOutputStream(), angle.getDegree(), startPage, endPage);
    }

    @PostMapping(path = "/extract/document/pages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void extractDocument(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "start") Integer startPage,
            @RequestParam(name = "end") Integer endPage,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_extract.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfEditService.extractPages(file, response.getOutputStream(), startPage, endPage);
    }

    @PostMapping(path = "/converter/image-to-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void converterImageToPdf(@RequestParam(name = "file") MultipartFile file,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_converter.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfConversionService.imageToPdf(file, response.getOutputStream());
    }

    @PostMapping(path = "/merge/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void merge(
            @Parameter(in = ParameterIn.DEFAULT, schema = @Schema(implementation = MultipartFilesRequest.class))
            @RequestPart(name = "files", required = false) MultipartFile[] files,
            HttpServletResponse response) throws IOException {
        String out = "files_merge.pdf";
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfEditService.merge(files, response.getOutputStream());
    }

    @PostMapping(path = "/split/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE})
    public void split(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "sizePerDocument", defaultValue = "1048576") Integer size,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        List<FilesDTO> pdfs = pdfEditService.split(file, size);

        String out = FileTools.getExtension(file.getOriginalFilename(), "_split.zip");
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        zipService.zip(pdfs, response.getOutputStream());
    }

    @PostMapping(path = "/compress/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void compress(@RequestParam(name = "file") MultipartFile file,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_compress.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfOptimizeService.compress(file, response.getOutputStream());
    }

    @PostMapping(path = "/remove", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void removePwd(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "password") String password,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_rm_pwd.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfSecurityService.removePassword(file, response.getOutputStream(), new String(Base64.getDecoder().decode(password)));
    }

    @PostMapping(path = "/converter/pdf-to-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE})
    public void converterPdfToImage(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "dpi", defaultValue = "300") Integer dpi,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        List<FilesDTO> pdfs = pdfConversionService.pdfToImage(file, dpi);
        String out = FileTools.getExtension(file.getOriginalFilename(), "_images.zip");
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        zipService.zip(pdfs, response.getOutputStream());
    }
    
    
    @PostMapping(path = "/watermark", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = {MediaType.APPLICATION_PDF_VALUE})
    public void watermark(@RequestParam(name = "file") MultipartFile file,
            @RequestParam(name = "angle") Angles angle,
            @RequestParam(name = "watermark", defaultValue = "") String watermarkText,
            HttpServletResponse response) throws IOException {
        log.info("Type: {}", file.getContentType());
        String out = FileTools.getExtension(file.getOriginalFilename(), "_watermark.pdf");
        response.setContentType(MediaType.APPLICATION_PDF_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + out + "\"");
        pdfEditService.watermark(file, response.getOutputStream(), watermarkText, angle.getDegree());
    }

    @PostMapping(value = "/converter/pdf-to-markdown", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = "text/markdown")
    public ResponseEntity<String> converterPdfToMarkdown(
            @Parameter(description = "PDF a convertir") @RequestPart("file") MultipartFile file,
            @Parameter(description = "Insertar --- entre páginas")
            @RequestParam(defaultValue = "false") boolean pageSeparators,
            @Parameter(description = "Eliminar números de página sueltos")
            @RequestParam(defaultValue = "true") boolean removePageNumbers,
            @Parameter(description = "Modo de OCR; si se omite, el configurado en el servidor")
            @RequestParam(required = false) OcrMode ocr,
            @Parameter(description = "Idiomas de Tesseract", example = "spa+eng")
            @RequestParam(required = false) String lang) throws IOException {

        var options = new ConversionOptionsDTO(pageSeparators, removePageNumbers, ocr, lang);
        ResponseDTO<ConversionResultDTO> result = pdfToMarkdownService.convert(file, options);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(FileTools.getExtension(file.getOriginalFilename(), ".md"), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .header("X-Page-Count", String.valueOf(result.getContent().pageCount()))
                .header("X-Ocr-Pages", result.getContent().ocrPages().stream()
                        .map(String::valueOf)
                        .collect(Collectors.joining(",")))
                .body(result.getContent().markdown());
    }

    private class MultipartFilesRequest extends ArrayList<MultipartFile> {
    }

}
