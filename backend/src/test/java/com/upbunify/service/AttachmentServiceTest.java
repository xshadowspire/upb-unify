package com.upbunify.service;

import com.upbunify.model.Account;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.AttachmentRepository;
import com.upbunify.storage.StorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The file checks of AttachmentService, and its storage limits with the repositories mocked. */
public class AttachmentServiceTest {

    private static final long MB = 1024 * 1024;
    private final AttachmentRepository attachments = mock(AttachmentRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final FastContentFilterService filter = mock(FastContentFilterService.class);
    private final StorageService storage = mock(StorageService.class);
    private final AttachmentService service = new AttachmentService(attachments, accounts,
            mock(PostRepository.class), mock(PermissionService.class), filter, storage);

    @BeforeEach
    public void setUp() {
        Account ana = new Account("ana", "ana@stud.acs.upb.ro", "hash");
        ana.setId(7L);
        when(accounts.findByUsername("ana")).thenReturn(Optional.of(ana));
        when(filter.sanitize(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        when(attachments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static MockMultipartFile pdf(long size) {
        byte[] content = new byte[(int) size];
        System.arraycopy(PDF, 0, content, 0, PDF.length);
        return new MockMultipartFile("file", "notes.pdf", "application/pdf", content);
    }

    /**
     * Ana has uploaded 44 MB in the last 24 hours and sends 6 MB, then the same with one byte more already used.
     * Expected result: exactly 50 MB a day passes, one byte over is refused before anything reaches the storage.
     */
    @Test
    public void testDailyLimitIs50MbInTheLast24Hours() {
        ArgumentCaptor<Instant> since = ArgumentCaptor.forClass(Instant.class);
        when(attachments.sumSizeByOwnerSince(eq(7L), since.capture())).thenReturn(44 * MB, 44 * MB + 1);

        service.upload(pdf(6 * MB), "ana");
        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> service.upload(pdf(6 * MB), "ana"));

        assertEquals("You can upload at most 50 MB of files a day", refused.getMessage());
        assertEquals(24, Duration.between(since.getValue(), Instant.now()).toHours());
        verify(storage, times(1)).store(anyString(), any(InputStream.class), anyLong(), anyString());
    }

    /**
     * The demo already stores 494 MB and a 6 MB file comes, then the same with one byte more stored.
     * Expected result: exactly 500 MB in total passes, one byte over is refused.
     */
    @Test
    public void testTotalLimitIs500Mb() {
        when(attachments.sumSize()).thenReturn(494 * MB, 494 * MB + 1);

        service.upload(pdf(6 * MB), "ana");
        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class, () -> service.upload(pdf(6 * MB), "ana"));

        assertEquals("The file storage of the demo is full", refused.getMessage());
        verify(storage, times(1)).store(anyString(), any(InputStream.class), anyLong(), anyString());
    }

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
