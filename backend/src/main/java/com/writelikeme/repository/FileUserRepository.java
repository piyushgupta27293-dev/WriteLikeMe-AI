package com.writelikeme.repository;

import com.writelikeme.entity.UserAccount;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
public class FileUserRepository implements UserRepository {
    private final ObjectMapper objectMapper;
    private final Path usersFile;
    private final Map<String, UserAccount> accounts = new HashMap<>();

    public FileUserRepository(
            ObjectMapper objectMapper,
            @Value("${app.data-dir:./data}") String dataDirectory) {
        this.objectMapper = objectMapper;
        this.usersFile = Path.of(dataDirectory).toAbsolutePath().normalize().resolve("users.json");
        loadExistingAccounts();
    }

    @Override
    public synchronized Optional<UserAccount> findByEmail(String email) {
        return Optional.ofNullable(accounts.get(email));
    }

    @Override
    public synchronized UserAccount saveNew(UserAccount account) {
        if (accounts.containsKey(account.email())) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        accounts.put(account.email(), account);
        persistAccounts();
        return account;
    }

    @Override
    public synchronized UserAccount update(UserAccount account) {
        if (!accounts.containsKey(account.email())) {
            throw new IllegalArgumentException("Account not found.");
        }
        accounts.put(account.email(), account);
        persistAccounts();
        return account;
    }

    private void loadExistingAccounts() {
        if (!Files.exists(usersFile)) {
            return;
        }
        try {
            var storedAccounts = objectMapper.readValue(usersFile.toFile(), new TypeReference<Map<String, UserAccount>>() {});
            accounts.putAll(storedAccounts);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not read the local account store.", exception);
        }
    }

    private void persistAccounts() {
        try {
            Files.createDirectories(usersFile.getParent());
            Path tempFile = usersFile.resolveSibling(usersFile.getFileName() + ".tmp");
            objectMapper.writeValue(tempFile.toFile(), accounts);
            try {
                Files.move(tempFile, usersFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicMoveNotSupported) {
                Files.move(tempFile, usersFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save account data to the local account store.", exception);
        }
    }
}
