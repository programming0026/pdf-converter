package com.juniverse.pdf.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

/**
 *
 * @author Java Universe
 */
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class FilesDTO {
    /** Name of the file, including its extension. */
    private String fileName;

    /** Content of the file, encoded in Base64. */
    private String file;
}
