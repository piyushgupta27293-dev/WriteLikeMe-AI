package com.writelikeme.service;

import com.writelikeme.dto.LoginRequest;
import com.writelikeme.dto.ProfileResponse;
import com.writelikeme.dto.ProfileUpdateRequest;
import com.writelikeme.dto.SignUpRequest;
import com.writelikeme.entity.UserAccount;
import com.writelikeme.repository.UserRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserService {
    private static final long MAX_PHOTO_BYTES = 3 * 1024 * 1024;
    private final UserRepository repository;
    private final PasswordHasher passwordHasher;
    private final Path dataDirectory;

    public UserService(
            UserRepository repository,
            PasswordHasher passwordHasher,
            @Value("${app.data-dir:./data}") String dataDirectory) {
        this.repository = repository;
        this.passwordHasher = passwordHasher;
        this.dataDirectory = Path.of(dataDirectory).toAbsolutePath().normalize();
    }

    public ProfileResponse signup(SignUpRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Signup details are required.");
        }
        String name = requiredText(request.name(), "Name", 100);
        String email = normalizeEmail(request.email());
        String phone = normalizePhone(request.phone());
        if (request.password() == null || request.password().length() < 8 || request.password().length() > 128) {
            throw new IllegalArgumentException("Password must contain 8 to 128 characters.");
        }
        String salt = passwordHasher.newSalt();
        UserAccount account = new UserAccount(
                email, name, phone, "", "", "", "", salt, passwordHasher.hash(request.password(), salt));
        repository.saveNew(account);
        return toProfile(account);
    }

    public ProfileResponse login(LoginRequest request) {
        if (request == null || request.email() == null || request.password() == null) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        UserAccount account = repository.findByEmail(email).orElse(null);
        if (account == null || !passwordHasher.matches(request.password(), account.passwordSalt(), account.passwordHash())) {
            throw new IllegalArgumentException("Email or password is incorrect.");
        }
        return toProfile(account);
    }

    public ProfileResponse getProfile(String email) {
        return toProfile(requireAccount(email));
    }

    public ProfileResponse updateProfile(String email, ProfileUpdateRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Profile details are required.");
        }
        UserAccount current = requireAccount(email);
        UserAccount updated = new UserAccount(
                current.email(),
                requiredText(request.name(), "Name", 100),
                normalizePhone(request.phone()),
                normalizeUrl(request.website(), "Website"),
                normalizeUrl(request.linkedinUrl(), "LinkedIn link"),
                normalizeUrl(request.githubUrl(), "GitHub link"),
                current.photoPath(),
                current.passwordSalt(),
                current.passwordHash());
        return toProfile(repository.update(updated));
    }

    public ProfileResponse updatePhoto(String email, MultipartFile upload) {
        if (upload == null || upload.isEmpty()) {
            throw new IllegalArgumentException("Choose a profile photo to upload.");
        }
        if (upload.getSize() > MAX_PHOTO_BYTES) {
            throw new IllegalArgumentException("Profile photos must be 3 MB or smaller.");
        }
        String extension;
        String contentType = upload.getContentType();
        if ("image/png".equalsIgnoreCase(contentType)) {
            extension = ".png";
        } else if ("image/jpeg".equalsIgnoreCase(contentType)) {
            extension = ".jpg";
        } else {
            throw new IllegalArgumentException("Profile photos must be PNG or JPG images.");
        }

        try {
            byte[] imageBytes = upload.getBytes();
            if (!isSafeImage(imageBytes)) {
                throw new IllegalArgumentException("The uploaded profile photo is not a valid image.");
            }
            String relativePath = "profile-images/" + UUID.randomUUID() + extension;
            Path photoPath = dataDirectory.resolve(relativePath).normalize();
            if (!photoPath.startsWith(dataDirectory)) {
                throw new IllegalArgumentException("Invalid profile photo path.");
            }
            Files.createDirectories(photoPath.getParent());
            Files.write(photoPath, imageBytes);
            UserAccount current = requireAccount(email);
            UserAccount updated = new UserAccount(
                    current.email(), current.name(), current.phone(), current.website(),
                    current.linkedinUrl(), current.githubUrl(), relativePath,
                    current.passwordSalt(), current.passwordHash());
            return toProfile(repository.update(updated));
        } catch (IOException exception) {
            throw new IllegalStateException("Could not store the profile photo.", exception);
        }
    }

    public Path getPhotoPath(String email) {
        UserAccount account = requireAccount(email);
        if (account.photoPath().isBlank()) {
            throw new IllegalArgumentException("No profile photo has been uploaded.");
        }
        Path photoPath = dataDirectory.resolve(account.photoPath()).normalize();
        if (!photoPath.startsWith(dataDirectory) || !Files.isRegularFile(photoPath)) {
            throw new IllegalStateException("The saved profile photo is missing.");
        }
        return photoPath;
    }

    private UserAccount requireAccount(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Sign in to access your profile.");
        }
        return repository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Account not found."));
    }

    private ProfileResponse toProfile(UserAccount account) {
        String photoUrl = account.photoPath().isBlank() ? "" : "/api/profile/photo";
        return new ProfileResponse(
                account.name(), account.email(), account.phone(), account.website(),
                account.linkedinUrl(), account.githubUrl(), photoUrl);
    }

    private String normalizeEmail(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Email is required.");
        }
        String email = value.strip().toLowerCase(Locale.ROOT);
        if (email.length() > 254 || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        return email;
    }

    private String normalizePhone(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String phone = value.strip();
        if (phone.length() > 30 || !phone.matches("^[+0-9()\\-\\s]{5,30}$")) {
            throw new IllegalArgumentException("Enter a valid phone number.");
        }
        return phone;
    }

    private String normalizeUrl(String value, String label) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String url = value.strip();
        if (url.length() > 300) {
            throw new IllegalArgumentException(label + " must be no longer than 300 characters.");
        }
        try {
            URI parsed = new URI(url);
            if (!("http".equalsIgnoreCase(parsed.getScheme()) || "https".equalsIgnoreCase(parsed.getScheme()))
                    || parsed.getHost() == null) {
                throw new IllegalArgumentException(label + " must be a valid http:// or https:// link.");
            }
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException(label + " must be a valid http:// or https:// link.", exception);
        }
        return url;
    }

    private boolean isSafeImage(byte[] imageBytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(imageBytes))) {
            if (input == null) {
                return false;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return false;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                return width > 0 && height > 0 && width <= 6000 && height <= 6000
                        && reader.read(0) != null;
            } finally {
                reader.dispose();
            }
        }
    }

    private String requiredText(String value, String label, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new IllegalArgumentException(label + " is required and must be at most " + maxLength + " characters.");
        }
        return value.strip();
    }
}
