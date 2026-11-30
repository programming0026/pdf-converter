package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.TextLineDTO;

import java.util.List;

public interface MarkdownRenderer {
	String render(List<TextLineDTO> lines, ConversionOptionsDTO options);
}
