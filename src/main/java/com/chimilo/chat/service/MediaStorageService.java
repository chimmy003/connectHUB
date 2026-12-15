package com.chimilo.chat.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.chimilo.chat.dto.StoredMedia;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MediaStorageService {
    private static final long MAX_CHAT_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_VOICE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_PROFILE_IMAGE_BYTES = 3L * 1024 * 1024;
    private static final long MAX_DOCUMENT_BYTES = 10L * 1024 * 1024;
    private static final int MAX_IMAGE_EDGE = 6000;
    private static final long MAX_IMAGE_PIXELS = 24_000_000L;

    private final Path storageDirectory;

    public MediaStorageService(@Value("${app.media.storage-dir:./uploads}") String storageDirectory) {
        this.storageDirectory = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    public StoredMedia storeChatUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw badRequest("Choose an image or voice note to upload.");
        }

        String mimeType = normalizedMimeType(file.getContentType());
        if (mimeType.startsWith("image/")) {
            return storeImage(file, mimeType, MAX_CHAT_IMAGE_BYTES, "IMAGE");
        }
        if (mimeType.startsWith("audio/")) {
            return storeVoiceNote(file, mimeType);
        }
        if (isSupportedDocumentType(mimeType)) {
            return storeDocument(file, mimeType);
        }
        throw new ResponseStatusException(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Share a JPEG/PNG image, supported audio recording, PDF, Office document, TXT, or CSV file.");
    }

    public StoredMedia copyChatUpload(String key, String type, String mimeType) {
        String extension = extensionFor(mimeType);
        if (!"IMAGE".equals(type) && !"VOICE".equals(type) && !"DOCUMENT".equals(type)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
        }
        Path source = resolve(key, mimeType);
        try {
            byte[] content = Files.readAllBytes(source);
            long maxBytes = "IMAGE".equals(type) ? MAX_CHAT_IMAGE_BYTES
                    : "VOICE".equals(type) ? MAX_VOICE_BYTES : MAX_DOCUMENT_BYTES;
            if (content.length == 0 || content.length > maxBytes || extension.isBlank()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
            }
            if ("IMAGE".equals(type)) {
                validateImage(content, mimeType);
            } else if ("VOICE".equals(type) && !hasAudioSignature(content, mimeType)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
            } else if ("DOCUMENT".equals(type) && !hasDocumentSignature(content, mimeType)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
            }
            return save(content, type, mimeType);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.", exception);
        }
    }

    public String safeDocumentName(String originalName, String mimeType) {
        String filename = originalName == null ? "" : originalName.replace('\\', '/');
        int separator = filename.lastIndexOf('/');
        if (separator >= 0) {
            filename = filename.substring(separator + 1);
        }
        filename = filename.replaceAll("[\\p{Cntrl}]", "_").trim();
        int extensionSeparator = filename.lastIndexOf('.');
        String baseName = extensionSeparator > 0 ? filename.substring(0, extensionSeparator) : filename;
        baseName = baseName.trim();
        if (baseName.isEmpty()) {
            baseName = "shared-document";
        }
        if (baseName.length() > 200) {
            baseName = baseName.substring(0, 200);
        }
        return baseName + "." + extensionFor(mimeType);
    }

    public StoredMedia storeProfilePicture(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw badRequest("Choose a profile picture to upload.");
        }
        return storeImage(
                file, normalizedMimeType(file.getContentType()), MAX_PROFILE_IMAGE_BYTES, "PROFILE");
    }

    public Resource load(String key, String mimeType) {
        Path file = resolve(key, mimeType);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
        }
        return new FileSystemResource(file);
    }

    public void delete(String key, String mimeType) {
        try {
            Files.deleteIfExists(resolve(key, mimeType));
        } catch (IOException exception) {
            throw new IllegalStateException("Could not remove the stored media file.", exception);
        }
    }

    private StoredMedia storeImage(MultipartFile file, String mimeType, long maxBytes, String kind) {
        if (!"image/jpeg".equals(mimeType) && !"image/png".equals(mimeType)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Images must be JPEG or PNG.");
        }
        byte[] content = readAndCheckSize(file, maxBytes);
        validateImage(content, mimeType);
        return save(content, kind, mimeType);
    }

    private StoredMedia storeVoiceNote(MultipartFile file, String mimeType) {
        if (!isSupportedAudioType(mimeType)) {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Voice notes must use a supported audio format.");
        }
        byte[] content = readAndCheckSize(file, MAX_VOICE_BYTES);
        if (!hasAudioSignature(content, mimeType)) {
            throw badRequest("The uploaded file does not look like a supported audio recording.");
        }
        return save(content, "VOICE", mimeType);
    }

    private StoredMedia storeDocument(MultipartFile file, String mimeType) {
        byte[] content = readAndCheckSize(file, MAX_DOCUMENT_BYTES);
        if (!hasDocumentSignature(content, mimeType)) {
            throw badRequest("The uploaded document is invalid or does not match its file type.");
        }
        return save(content, "DOCUMENT", mimeType);
    }

    private boolean hasDocumentSignature(byte[] content, String mimeType) {
        if ("application/pdf".equals(mimeType)) {
            return startsWith(content, '%', 'P', 'D', 'F', '-');
        }
        if (isOfficeDocumentType(mimeType)) {
            if ("application/msword".equals(mimeType)
                    || "application/vnd.ms-excel".equals(mimeType)
                    || "application/vnd.ms-powerpoint".equals(mimeType)) {
                return startsWith(content, 0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1);
            }
            return startsWith(content, 'P', 'K', 0x03, 0x04)
                    || startsWith(content, 'P', 'K', 0x05, 0x06)
                    || startsWith(content, 'P', 'K', 0x07, 0x08);
        }
        if ("text/plain".equals(mimeType) || "text/csv".equals(mimeType)
                || "application/csv".equals(mimeType)) {
            try {
                StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content));
                return content.length > 0;
            } catch (java.nio.charset.CharacterCodingException exception) {
                return false;
            }
        }
        return false;
    }

    private boolean isSupportedDocumentType(String mimeType) {
        return "application/pdf".equals(mimeType)
                || isOfficeDocumentType(mimeType)
                || "text/plain".equals(mimeType)
                || "text/csv".equals(mimeType)
                || "application/csv".equals(mimeType);
    }

    private boolean isOfficeDocumentType(String mimeType) {
        return "application/msword".equals(mimeType)
                || "application/vnd.openxmlformats-officedocument.wordprocessingml.document".equals(mimeType)
                || "application/vnd.ms-excel".equals(mimeType)
                || "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet".equals(mimeType)
                || "application/vnd.ms-powerpoint".equals(mimeType)
                || "application/vnd.openxmlformats-officedocument.presentationml.presentation".equals(mimeType);
    }

    private byte[] readAndCheckSize(MultipartFile file, long maxBytes) {
        if (file.getSize() > maxBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "The uploaded file is too large.");
        }
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Could not read the uploaded file.", exception);
        }
    }

    private void validateImage(byte[] content, String mimeType) {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (imageInput == null) {
                throw badRequest("The uploaded image is invalid.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) {
                throw badRequest("The uploaded image is invalid.");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_IMAGE_EDGE || height > MAX_IMAGE_EDGE
                        || (long) width * height > MAX_IMAGE_PIXELS
                        || !mimeType.equals(reader.getFormatName().equalsIgnoreCase("jpg")
                                ? "image/jpeg"
                                : "image/" + reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw badRequest("The uploaded image is invalid or too large.");
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw badRequest("The uploaded image is invalid.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded image is invalid.", exception);
        }
    }

    private StoredMedia save(byte[] content, String type, String mimeType) {
        String key = UUID.randomUUID().toString();
        Path destination = resolve(key, mimeType);
        try {
            Files.createDirectories(storageDirectory);
            Files.write(destination, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return new StoredMedia(key, type, mimeType);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the uploaded file.", exception);
        }
    }

    private Path resolve(String key, String mimeType) {
        if (key == null || !key.matches(
                "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
        }
        Path file = storageDirectory.resolve(key + "." + extensionFor(mimeType)).normalize();
        if (!file.startsWith(storageDirectory)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
        }
        return file;
    }

    private String extensionFor(String mimeType) {
        return switch (mimeType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "audio/webm" -> "webm";
            case "audio/ogg" -> "ogg";
            case "audio/mp4" -> "m4a";
            case "audio/wav" -> "wav";
            case "application/pdf" -> "pdf";
            case "application/msword" -> "doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx";
            case "application/vnd.ms-excel" -> "xls";
            case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx";
            case "application/vnd.ms-powerpoint" -> "ppt";
            case "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx";
            case "text/plain" -> "txt";
            case "text/csv", "application/csv" -> "csv";
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
        };
    }

    private String normalizedMimeType(String contentType) {
        if (contentType == null) {
            return "";
        }
        String mimeType = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(mimeType)) {
            return "image/jpeg";
        }
        if ("audio/x-wav".equals(mimeType)) {
            return "audio/wav";
        }
        return mimeType;
    }

    private boolean isSupportedAudioType(String mimeType) {
        return "audio/webm".equals(mimeType)
                || "audio/ogg".equals(mimeType)
                || "audio/mp4".equals(mimeType)
                || "audio/wav".equals(mimeType);
    }

    private boolean hasAudioSignature(byte[] content, String mimeType) {
        if ("audio/webm".equals(mimeType)) {
            return startsWith(content, 0x1a, 0x45, 0xdf, 0xa3);
        }
        if ("audio/ogg".equals(mimeType)) {
            return startsWith(content, 'O', 'g', 'g', 'S');
        }
        if ("audio/wav".equals(mimeType)) {
            return startsWith(content, 'R', 'I', 'F', 'F')
                    && content.length >= 12
                    && content[8] == 'W' && content[9] == 'A'
                    && content[10] == 'V' && content[11] == 'E';
        }
        return "audio/mp4".equals(mimeType)
                && content.length >= 8
                && content[4] == 'f' && content[5] == 't'
                && content[6] == 'y' && content[7] == 'p';
    }

    private boolean startsWith(byte[] content, int... signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if ((content[index] & 0xff) != (signature[index] & 0xff)) {
                return false;
            }
        }
        return true;
    }

    private ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
