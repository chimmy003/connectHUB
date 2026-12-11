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
}
