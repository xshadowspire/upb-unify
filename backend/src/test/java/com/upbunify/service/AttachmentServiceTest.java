package com.upbunify.service;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The file checks of AttachmentService that need no database. */
public class AttachmentServiceTest {

    private static final byte[] PDF = "%PDF-1.7 rest".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ZIP = {'P', 'K', 3, 4, 20, 0, 0, 0};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0};

    /**
     * A file's type comes from its first bytes and must match its extension.
     * Expected result: PDF and the ZIP-based Office files pass with their type; a photo renamed .pdf, a PDF renamed
     * .docx, an unknown extension and an empty file are refused.
     */
    @Test
    public void testTypeComesFromTheContentAndTheExtension() {
        assertEquals("application/pdf", AttachmentService.mimeType("Curs 1.PDF", PDF));
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                AttachmentService.mimeType("tema.docx", ZIP));
        assertEquals("application/zip", AttachmentService.mimeType("lab.zip", ZIP));

        assertThrows(IllegalArgumentException.class, () -> AttachmentService.mimeType("photo.pdf", JPEG));
        assertThrows(IllegalArgumentException.class, () -> AttachmentService.mimeType("notes.docx", PDF));
        assertThrows(IllegalArgumentException.class, () -> AttachmentService.mimeType("setup.exe", ZIP));
        assertThrows(IllegalArgumentException.class, () -> AttachmentService.mimeType("empty.pdf", new byte[0]));
    }

    /**
     * Names as browsers send them: with a Windows path, with characters a page could misuse, and very long.
     * Expected result: only the file name stays, odd characters become _, letters with diacritics stay, and a long
     * name keeps its end, so the extension survives.
     */
    @Test
    public void testNamesAreCleaned() {
        assertEquals("Curs 3 - Proiectare Logică.pdf", AttachmentService.safeName("C:\\Users\\ana\\Curs 3 - Proiectare Logică.pdf"));
        assertEquals("_script_.pdf", AttachmentService.safeName("<script>.pdf"));
        assertEquals("notes.pdf", AttachmentService.safeName("../../notes.pdf"));

        String longName = AttachmentService.safeName("a".repeat(300) + ".pdf");
        assertEquals(AttachmentService.MAX_NAME_LENGTH, longName.length());
        assertEquals(".pdf", longName.substring(longName.length() - 4));
    }
}
