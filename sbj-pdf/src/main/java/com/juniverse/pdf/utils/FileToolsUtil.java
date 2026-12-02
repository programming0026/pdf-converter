package com.juniverse.pdf.utils;

import org.springframework.util.StringUtils;

/**
 *
 * @author Java Universe
 */
public final class FileToolsUtil {
    
    private FileToolsUtil() {
        
    }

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
