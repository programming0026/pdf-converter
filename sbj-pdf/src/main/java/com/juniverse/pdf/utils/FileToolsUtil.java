package com.juniverse.pdf.utils;

import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.util.StringUtils;

/**
 *
 * @author Java Universe
 */
public final class FileToolsUtil {
    
    /** Characters below this code point are ASCII. */
    private static final int ASCII_LIMIT = 128;

    /** Utility class; it must not be instantiated. */
    private FileToolsUtil() {
        
    }

    /**
     * Replaces the extension of a file name.
     *
     * @param in the original file name, may be empty
     * @param ext the new extension, including the dot (for example {@code .md})
     * @return the file name with the new extension, or {@code unnamed + ext} if the name is empty
     */
    public static String getExtension(String in, String ext) {
        if (!StringUtils.hasText(in)) {
            return "unnamed" + ext;
        }
        int index = in.lastIndexOf(".");
        if (index < 0) {
            return in + ext;
        }
        return in.substring(0, index) + ext;
    }

    /**
     * Builds the {@code Content-Disposition} header value of a download named after the uploaded file. The client
     * controls the original name, so it is sanitized first: any folder, control character or quotation mark is
     * dropped, and names with non-ASCII characters are sent in the RFC 5987 form ({@code filename*=UTF-8''...}).
     *
     * @param originalName the name of the uploaded file, may be null or empty
     * @param ext the new extension, including the dot (for example {@code _split.zip})
     * @return the header value, for example {@code attachment; filename="doc_split.zip"}
     */
    public static String attachment(String originalName, String ext) {
        String name = getExtension(sanitize(originalName), ext);
        ContentDisposition.Builder builder = ContentDisposition.attachment();
        boolean ascii = name.chars().allMatch(c -> c < ASCII_LIMIT);
        return (ascii ? builder.filename(name) : builder.filename(name, StandardCharsets.UTF_8))
                .build().toString();
    }

    /**
     * Keeps only the last path segment of a name and replaces what must not appear in a header.
     *
     * @param name the file name, may be null
     * @return the name without folders, control characters or quotation marks
     */
    private static String sanitize(String name) {
        if (name == null) {
            return "";
        }
        String lastSegment = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        return lastSegment.replaceAll("[\\p{Cntrl}\"]", "_").strip();
    }
}
