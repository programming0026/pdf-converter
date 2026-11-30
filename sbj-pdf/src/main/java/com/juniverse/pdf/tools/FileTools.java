package com.juniverse.pdf.tools;

import org.springframework.util.StringUtils;

/**
 *
 * @author Java Universe
 */
public final class FileTools {
    
    private FileTools() {
        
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
