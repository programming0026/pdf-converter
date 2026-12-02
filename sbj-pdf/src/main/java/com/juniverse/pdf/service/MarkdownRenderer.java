package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.TextLineDTO;

import java.util.List;

/**
 * @author Java Universe
 */
public interface MarkdownRenderer {
	/**
	 * Renders text lines as Markdown.
	 *
	 * @param lines the text lines, in reading order
	 * @param options the conversion options
	 * @return the Markdown document
	 */
	String render(List<TextLineDTO> lines, ConversionOptionsDTO options);
}
