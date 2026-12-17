package com.rangmanch.account;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Internal persistence boundary; callers normalize logins before lookup. */
interface AccountRepository extends JpaRepository<Account, Long> {
    Optional<Account> findByLogin(String login);
}
