package com.rangmanch.account;

import java.util.List;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Internal AI-assisted persistence boundary. Owner IDs must come from authenticated identity. */
interface AccountWatchlistRepository extends Repository<AccountWatchlistEntry, Long> {
    AccountWatchlistEntry save(AccountWatchlistEntry entry);

    /** Membership check for callers holding the account mutation lock. */
    @Transactional(readOnly = true)
    boolean existsByAccount_IdAndTitleId(Long accountId, Long titleId);

    @Transactional(readOnly = true)
    @Query("select w.titleId from AccountWatchlistEntry w where w.account.id = :owner order by w.titleId")
    List<Long> findTitleIds(@Param("owner") Long owner);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from AccountWatchlistEntry w where w.account.id = :owner and w.titleId = :title")
    int removeTitle(@Param("owner") Long owner, @Param("title") Long title);
}
