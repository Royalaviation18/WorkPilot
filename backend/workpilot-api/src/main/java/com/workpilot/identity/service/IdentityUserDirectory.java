package com.workpilot.identity.service;

import com.workpilot.identity.domain.User;
import com.workpilot.identity.repository.UserRepository;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default in-process implementation of {@link UserDirectory} backed by {@link UserRepository}.
 */
@Service
@Transactional(readOnly = true)
public class IdentityUserDirectory implements UserDirectory {

    private final UserRepository userRepository;

    public IdentityUserDirectory(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Optional<UserSummary> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalized).map(IdentityUserDirectory::toSummary);
    }

    @Override
    public Map<UUID, UserSummary> findAllByIds(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds).stream()
                .map(IdentityUserDirectory::toSummary)
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
    }

    private static UserSummary toSummary(User user) {
        return new UserSummary(user.getId(), user.getEmail(), user.getFullName(), user.isActive());
    }
}
