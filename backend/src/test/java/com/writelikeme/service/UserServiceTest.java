package com.writelikeme.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.writelikeme.dto.LoginRequest;
import com.writelikeme.dto.ProfileUpdateRequest;
import com.writelikeme.dto.SignUpRequest;
import com.writelikeme.repository.FileUserRepository;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.ObjectMapper;

class UserServiceTest {
    @TempDir
    Path tempDirectory;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(
                new FileUserRepository(new ObjectMapper(), tempDirectory.toString()),
                new PasswordHasher(),
                tempDirectory.toString());
    }

    @Test
    void signsUpHashesPasswordAndSupportsLogin() throws Exception {
        var profile = service.signup(new SignUpRequest("Asha Patel", "ASHA@example.com", "+1 555 123 4567", "strong-pass-1"));

        assertEquals("asha@example.com", profile.email());
        assertEquals("Asha Patel", service.login(new LoginRequest("asha@example.com", "strong-pass-1")).name());
        assertThrows(IllegalArgumentException.class, () -> service.login(new LoginRequest("asha@example.com", "wrong-pass")));
        String stored = Files.readString(tempDirectory.resolve("users.json"));
        assertFalse(stored.contains("strong-pass-1"));

        UserService restarted = new UserService(
                new FileUserRepository(new ObjectMapper(), tempDirectory.toString()),
                new PasswordHasher(),
                tempDirectory.toString());
        assertEquals("Asha Patel", restarted.login(new LoginRequest("asha@example.com", "strong-pass-1")).name());
    }

    @Test
    void updatesContactAndWebsiteLinks() {
        service.signup(new SignUpRequest("Asha", "asha@example.com", "", "strong-pass-1"));
        var updated = service.updateProfile(
                "asha@example.com",
                new ProfileUpdateRequest(
                        "Asha Patel",
                        "+1 555 111 2222",
                        "https://example.com",
                        "https://linkedin.com/in/asha",
                        "https://github.com/asha"));

        assertEquals("Asha Patel", updated.name());
        assertEquals("https://example.com", updated.website());
        assertEquals("https://github.com/asha", updated.githubUrl());
        assertThrows(
                IllegalArgumentException.class,
                () -> service.updateProfile(
                        "asha@example.com",
                        new ProfileUpdateRequest("Asha", "", "javascript:alert(1)", "", "")));
    }

    @Test
    void storesValidProfilePhotoAndRejectsInvalidImage() throws Exception {
        service.signup(new SignUpRequest("Asha", "asha@example.com", "", "strong-pass-1"));
        ByteArrayOutputStream imageOutput = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(3, 3, BufferedImage.TYPE_INT_RGB), "png", imageOutput);
        MockMultipartFile validImage = new MockMultipartFile(
                "file", "profile.png", "image/png", imageOutput.toByteArray());
        var profile = service.updatePhoto("asha@example.com", validImage);
        assertEquals("/api/profile/photo", profile.photoUrl());
        assertTrue(Files.isRegularFile(service.getPhotoPath("asha@example.com")));

        MockMultipartFile invalidImage = new MockMultipartFile(
                "file", "bad.png", "image/png", "not-an-image".getBytes());
        assertThrows(IllegalArgumentException.class, () -> service.updatePhoto("asha@example.com", invalidImage));
    }
}
