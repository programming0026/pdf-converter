package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.FilesDTO;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 *
 * @author Java Universe
 */
public interface ZipService {

    /**
     * Writes the files into a ZIP archive.
     *
     * @param files the files to include
     * @param out the stream the ZIP is written to
     * @throws IOException if the archive cannot be written
     */
    void zip(List<FilesDTO> files, OutputStream out) throws IOException;
}
