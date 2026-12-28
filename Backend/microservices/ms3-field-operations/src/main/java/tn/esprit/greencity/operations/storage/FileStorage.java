package tn.esprit.greencity.operations.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import tn.esprit.greencity.operations.exception.BadRequestException;
import tn.esprit.greencity.operations.exception.ResourceNotFoundException;

/** Keeps uploaded photos and documents in a folder (a Docker volume); the database only stores their link. */
@Component
public class FileStorage {

    public record StoredFile(String name, String contentType) {
    }

    private final Path folder;

    public FileStorage(@Value("${greencity.uploads.dir}") Path folder) {
        this.folder = folder.toAbsolutePath().normalize();
    }

    /** The type is read from the content: the name and type announced by the browser prove nothing. */
    public StoredFile store(MultipartFile file) {
        try {
            byte[] content = file.getBytes();
            String extension = extensionOf(content);
            String name = UUID.randomUUID() + "." + extension;
            Files.createDirectories(folder);
            Files.write(folder.resolve(name), content);
            return new StoredFile(name, contentTypeOf(name));
        } catch (IOException ex) {
            throw new UncheckedIOException("The file could not be stored", ex);
        }
    }

    public Resource load(String name) {
        Path path = resolve(name);
        if (!Files.isRegularFile(path)) {
            throw new ResourceNotFoundException("File not found: " + name);
        }
        return new FileSystemResource(path);
    }

    public void delete(String name) {
        try {
            Files.deleteIfExists(resolve(name));
        } catch (IOException ex) {
            throw new UncheckedIOException("The file could not be deleted", ex);
        }
    }

    public static String contentTypeOf(String name) {
        return name.endsWith(".jpg") ? "image/jpeg" : name.endsWith(".png") ? "image/png" : "application/pdf";
    }

    private Path resolve(String name) {
        Path path = folder.resolve(name).normalize();
        if (!path.startsWith(folder)) {
            throw new BadRequestException("Invalid file name");
        }
        return path;
    }

    private static String extensionOf(byte[] content) {
        if (startsWith(content, 0xFF, 0xD8, 0xFF)) {
            return "jpg";
        }
        if (startsWith(content, 0x89, 'P', 'N', 'G')) {
            return "png";
        }
        if (startsWith(content, '%', 'P', 'D', 'F')) {
            return "pdf";
        }
        throw new BadRequestException("Only JPEG or PNG images and PDF documents are accepted");
    }

    private static boolean startsWith(byte[] content, int... signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((content[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
