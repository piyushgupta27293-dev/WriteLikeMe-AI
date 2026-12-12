package com.writelikeme.controller;

import com.writelikeme.dto.LoginRequest;
import com.writelikeme.dto.ProfileResponse;
import com.writelikeme.dto.ProfileUpdateRequest;
import com.writelikeme.dto.SignUpRequest;
import com.writelikeme.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.file.Path;
import java.util.Objects;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {
    private static final String SESSION_EMAIL = "authenticatedEmail";
    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/auth/signup")
    public ProfileResponse signup(@RequestBody SignUpRequest request, HttpServletRequest servletRequest) {
        ProfileResponse profile = userService.signup(request);
        createSession(servletRequest, profile.email());
        return profile;
    }

    @PostMapping("/auth/login")
    public ProfileResponse login(@RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        ProfileResponse profile = userService.login(request);
        createSession(servletRequest, profile.email());
        return profile;
    }

    @GetMapping("/auth/me")
    public ProfileResponse currentUser(HttpSession session) {
        return userService.getProfile(authenticatedEmail(session));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/profile")
    public ProfileResponse updateProfile(
            HttpSession session,
            @RequestBody ProfileUpdateRequest request) {
        return userService.updateProfile(authenticatedEmail(session), request);
    }

    @PostMapping(value = "/profile/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse uploadPhoto(
            HttpSession session,
            @RequestParam("file") MultipartFile file) {
        return userService.updatePhoto(authenticatedEmail(session), file);
    }

    @GetMapping("/profile/photo")
    public ResponseEntity<Resource> profilePhoto(HttpSession session) {
        Path photoPath = userService.getPhotoPath(authenticatedEmail(session));
        MediaType mediaType = MediaTypeFactory.getMediaType(photoPath.getFileName().toString())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        mediaType = Objects.requireNonNull(mediaType);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .contentType(mediaType)
                .body(new FileSystemResource(photoPath));
    }

    private void createSession(HttpServletRequest request, String email) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(SESSION_EMAIL, email);
    }

    private String authenticatedEmail(HttpSession session) {
        Object email = session.getAttribute(SESSION_EMAIL);
        if (!(email instanceof String value) || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to continue.");
        }
        return value;
    }
}
