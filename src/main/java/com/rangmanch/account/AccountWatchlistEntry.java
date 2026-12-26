package com.rangmanch.account;

import jakarta.persistence.*;
import java.util.Objects;

/** AI-assisted persistence model; not exposed through HTTP. */
@Entity
@Table(name = "account_watchlist", uniqueConstraints =
    @UniqueConstraint(name = "uk_account_watchlist_title", columnNames = {"account_id", "title_id"}))
class AccountWatchlistEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private Account account;

    @Column(name = "title_id", nullable = false, updatable = false)
    private Long titleId;

    protected AccountWatchlistEntry() {}

    AccountWatchlistEntry(Account account, Long titleId) {
        this.account = Objects.requireNonNull(account);
        if (titleId == null || titleId <= 0) {
            throw new IllegalArgumentException("Invalid title ID");
        }
        this.titleId = titleId;
    }

    Long getId() { return id; }
    Long getTitleId() { return titleId; }
}
