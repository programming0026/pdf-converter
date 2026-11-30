package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

public interface PdfToMarkdownConverter {
	ResponseDTO<ConversionResultDTO> convert(MultipartFile file, ConversionOptionsDTO options) throws IOException;
}
