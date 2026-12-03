package com.juniverse.pdf.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.juniverse.pdf.dto.FilesDTO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link ZipServiceImpl}.
 *
 * @author Java Universe
 */
class ZipServiceImplTest {

    private final ZipService zipService = new ZipServiceImpl();

    private static FilesDTO file(String name, String content) {
        return new FilesDTO(name, Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.UTF_8)));
    }

    private static Map<String, byte[]> unzip(byte[] zip) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                entries.put(entry.getName(), in.readAllBytes());
            }
        }
        return entries;
    }

    @Test
    void writesEachFileAsAnEntryWithItsDecodedContent() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        zipService.zip(List.of(file("a.pdf", "first"), file("b.pdf", "second")), out);

        Map<String, byte[]> entries = unzip(out.toByteArray());
        assertEquals(List.of("a.pdf", "b.pdf"), List.copyOf(entries.keySet()));
        assertArrayEquals("first".getBytes(StandardCharsets.UTF_8), entries.get("a.pdf"));
        assertArrayEquals("second".getBytes(StandardCharsets.UTF_8), entries.get("b.pdf"));
    }

    @Test
    void emptyListProducesAValidEmptyArchive() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        zipService.zip(List.of(), out);

        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            assertNull(in.getNextEntry());
        }
    }

    @Test
    void invalidBase64ContentIsRejected() {
        List<FilesDTO> files = List.of(new FilesDTO("bad.pdf", "not base64 !!"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        assertThrows(IllegalArgumentException.class, () -> zipService.zip(files, out));
    }
}
