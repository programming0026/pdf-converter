package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author Java Universe
 */
@Service
public class MarkdownRendererImpl implements MarkdownRenderer {
	/** A line that starts with a bullet symbol. */
	private static final Pattern BULLET = Pattern.compile("^[•●▪◦‣∙·\\-*–]\\s+(.*)$");

	/** A line that starts with a number followed by a dot or a parenthesis. */
	private static final Pattern NUMBERED = Pattern.compile("^(\\d{1,3})[.)]\\s+(.*)$");

	/** A line that only holds a page number, such as {@code 12} or {@code Página 3 de 10}. */
	private static final Pattern PAGE_NUMBER = Pattern.compile(
			"^(p[aá]g(ina)?\\.?\\s*)?\\d{1,4}(\\s*(/|de)\\s*\\d{1,4})?$",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

	/** Longer lines are never headings. */
	private static final int MAX_HEADING_LENGTH = 120;

	/**
	 * Renders text lines as Markdown, detecting headings, lists and paragraphs.
	 *
	 * @param lines the text lines, in reading order
	 * @param options the conversion options
	 * @return the Markdown document
	 */
	@Override
	public String render(List<TextLineDTO> lines, ConversionOptionsDTO options) {
		float bodySize = detectBodyFontSize(lines);
		var markdown = new StringBuilder();
		var paragraph = new StringBuilder();
		int currentPage = lines.isEmpty() ? 1 : lines.getFirst().pageNumber();

		for (TextLineDTO line : lines) {
			if (line.isBlank()) {
				continue;
			}
			String text = line.text().strip();

			if (line.pageNumber() != currentPage) {
				flushParagraph(markdown, paragraph);
				if (options.pageSeparators()) {
					markdown.append("---\n\n");
				}
				currentPage = line.pageNumber();
			}

			if (options.removePageNumbers() && PAGE_NUMBER.matcher(text).matches()) {
				continue;
			}

			int headingLevel = headingLevel(line, bodySize);
			if (headingLevel > 0) {
				flushParagraph(markdown, paragraph);
				markdown.repeat("#", headingLevel).append(' ').append(text).append("\n\n");
				continue;
			}

			Matcher bullet = BULLET.matcher(text);
			if (bullet.matches()) {
				flushParagraph(markdown, paragraph);
				markdown.append("- ").append(bullet.group(1)).append('\n');
				continue;
			}

			Matcher numbered = NUMBERED.matcher(text);
			if (numbered.matches()) {
				flushParagraph(markdown, paragraph);
				markdown.append(numbered.group(1)).append(". ").append(numbered.group(2)).append('\n');
				continue;
			}

			appendToParagraph(paragraph, text);
			if (line.paragraphEnd()) {
				flushParagraph(markdown, paragraph);
			}
		}
		flushParagraph(markdown, paragraph);
		return normalizeBlankLines(markdown.toString());
	}

	/**
	 * Detects the body font size as the size used by most characters (a character-weighted mode).
	 *
	 * @param lines the text lines
	 * @return the body font size, or 12 if there are no lines
	 */
	private static float detectBodyFontSize(List<TextLineDTO> lines) {
		Map<Integer, Integer> weightBySize = new HashMap<>();
		for (TextLineDTO line : lines) {
			int key = Math.round(line.fontSize() * 2);
			weightBySize.merge(key, line.text().length(), Integer::sum);
		}
		return weightBySize.entrySet().stream()
				.max(Map.Entry.comparingByValue())
				.map(entry -> entry.getKey() / 2f)
				.orElse(12f);
	}

	/**
	 * Decides whether a line looks like a heading.
	 *
	 * @param line the line to check
	 * @param bodySize the body font size
	 * @return 1 to 4 if the line looks like a heading, or 0 for normal text
	 */
	private static int headingLevel(TextLineDTO line, float bodySize) {
		String text = line.text();
		if (text.length() > MAX_HEADING_LENGTH || bodySize <= 0) {
			return 0;
		}
		float ratio = line.fontSize() / bodySize;
		if (ratio >= 1.6f) {
			return 1;
		}
		if (ratio >= 1.35f) {
			return 2;
		}
		if (ratio >= 1.15f) {
			return 3;
		}
		if (line.bold() && text.length() <= 80 && !text.endsWith(".") && !text.endsWith(",")) {
			return 4;
		}
		return 0;
	}

	/**
	 * Joins a line to the current paragraph, repairing words split with a hyphen.
	 *
	 * @param paragraph the paragraph being built
	 * @param text the line to append
	 */
	private static void appendToParagraph(StringBuilder paragraph, String text) {
		if (paragraph.isEmpty()) {
			paragraph.append(text);
			return;
		}
		int last = paragraph.length() - 1;
		boolean hyphenated = paragraph.charAt(last) == '-'
				&& last > 0 && Character.isLetter(paragraph.charAt(last - 1))
				&& Character.isLowerCase(text.charAt(0));
		if (hyphenated) {
			paragraph.setLength(last);
			paragraph.append(text);
		} else {
			paragraph.append(' ').append(text);
		}
	}

	/**
	 * Writes the current paragraph to the Markdown output and clears it.
	 *
	 * @param markdown the Markdown output
	 * @param paragraph the paragraph being built
	 */
	private static void flushParagraph(StringBuilder markdown, StringBuilder paragraph) {
		if (!paragraph.isEmpty()) {
			if (!markdown.isEmpty() && !markdown.toString().endsWith("\n\n")) {
				markdown.append('\n');
			}
			markdown.append(paragraph).append("\n\n");
			paragraph.setLength(0);
		}
	}

	/**
	 * Collapses consecutive blank lines into one and guarantees a final line break.
	 *
	 * @param markdown the Markdown text
	 * @return the normalized text
	 */
	private static String normalizeBlankLines(String markdown) {
		return markdown.replaceAll("\n{3,}", "\n\n").strip() + "\n";
	}
}
