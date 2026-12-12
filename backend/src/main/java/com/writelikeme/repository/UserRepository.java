package com.writelikeme.repository;

import com.writelikeme.entity.UserAccount;
import java.util.Optional;

public interface UserRepository {
    Optional<UserAccount> findByEmail(String email);

    UserAccount saveNew(UserAccount account);

    UserAccount update(UserAccount account);
}
