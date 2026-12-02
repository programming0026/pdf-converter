package com.juniverse.pdf.utils;

import org.springframework.util.StringUtils;

/**
 *
 * @author Java Universe
 */
public final class FileToolsUtil {
    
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
}
