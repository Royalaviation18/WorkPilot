package com.workpilot.identity.service;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Public read-only contract for other modules to look up registered users.
 */
public interface UserDirectory {

    Optional<UserSummary> findByEmail(String email);

    Map<UUID, UserSummary> findAllByIds(Collection<UUID> userIds);
}
