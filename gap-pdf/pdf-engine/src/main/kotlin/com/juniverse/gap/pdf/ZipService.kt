package com.juniverse.gap.pdf

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Creates ZIP archives.
 *
 * @author Java Universe
 */
class ZipService {
    /**
     * Writes the files into a ZIP archive.
     *
     * @param files the files to include
     * @param output the ZIP file to create
     */
    fun zip(files: List<File>, output: File) {
        ZipOutputStream(FileOutputStream(output).buffered()).use { zip ->
            files.forEach { file ->
                zip.putNextEntry(ZipEntry(file.name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}
