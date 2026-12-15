package com.chimilo.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import com.chimilo.chat.dto.StoredMedia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class MediaStorageServiceTest {
    @TempDir
    Path storageDirectory;

    @Test
    void storesValidPngImageOutsideStaticResources() throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", png);
        MediaStorageService storage = new MediaStorageService(storageDirectory.toString());
        MockMultipartFile upload = new MockMultipartFile(
                "file", "picture.png", "image/png", png.toByteArray());

        StoredMedia stored = storage.storeProfilePicture(upload);

        assertEquals("PROFILE", stored.type());
        assertEquals("image/png", stored.mimeType());
        assertTrue(Files.isRegularFile(storageDirectory.resolve(stored.key() + ".png")));
    }

    @Test
    void rejectsImageContentThatDoesNotMatchItsMimeType() throws Exception {
        MediaStorageService storage = new MediaStorageService(storageDirectory.toString());
        MockMultipartFile upload = new MockMultipartFile(
                "file", "picture.jpg", "image/jpeg", "not an image".getBytes());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> storage.storeProfilePicture(upload));

        assertEquals(400, exception.getStatusCode().value());
        try (var files = Files.list(storageDirectory)) {
            assertTrue(files.findAny().isEmpty());
        }
    }

    @Test
    void storesValidPdfAndNormalizesItsDownloadName() {
        MediaStorageService storage = new MediaStorageService(storageDirectory.toString());
        MockMultipartFile upload = new MockMultipartFile(
                "file", "C:\\private\\notes.txt", "application/pdf", "%PDF-1.7\nbody".getBytes());

        StoredMedia stored = storage.storeChatUpload(upload);

        assertEquals("DOCUMENT", stored.type());
        assertEquals("application/pdf", stored.mimeType());
        assertEquals("notes.pdf", storage.safeDocumentName(upload.getOriginalFilename(), stored.mimeType()));
        assertTrue(Files.isRegularFile(storageDirectory.resolve(stored.key() + ".pdf")));
    }

    @Test
    void rejectsUnsupportedDocumentTypes() {
        MediaStorageService storage = new MediaStorageService(storageDirectory.toString());
        MockMultipartFile upload = new MockMultipartFile(
                "file", "page.html", "text/html", "<script>alert(1)</script>".getBytes());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> storage.storeChatUpload(upload));

        assertEquals(415, exception.getStatusCode().value());
    }

    @Test
    void copiesDocumentToASeparateAttachmentKeyWhenForwarded() {
        MediaStorageService storage = new MediaStorageService(storageDirectory.toString());
        MockMultipartFile upload = new MockMultipartFile(
                "file", "notes.pdf", "application/pdf", "%PDF-1.7\nbody".getBytes());
        StoredMedia source = storage.storeChatUpload(upload);

        StoredMedia copy = storage.copyChatUpload(source.key(), source.type(), source.mimeType());

        assertEquals("DOCUMENT", copy.type());
        assertTrue(!source.key().equals(copy.key()));
        assertTrue(Files.isRegularFile(storageDirectory.resolve(copy.key() + ".pdf")));
    }
}
