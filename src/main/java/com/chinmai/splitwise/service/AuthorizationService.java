package com.chinmai.splitwise.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.chinmai.splitwise.entity.User;
import com.chinmai.splitwise.repository.GroupMembershipRepository;
import com.chinmai.splitwise.repository.UserRepository;

/**
 * Resolves the authenticated caller and enforces group membership / ownership checks.
 */
@Service
public class AuthorizationService {

    private final UserRepository userRepository;
    private final GroupMembershipRepository membershipRepository;

    public AuthorizationService(
            UserRepository userRepository,
            GroupMembershipRepository membershipRepository) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    /** Returns the currently authenticated {@link User}, or throws {@link AccessDeniedException}. */
    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Authentication required");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
    }

    /** Verifies that the authenticated user is a member of {@code groupId}. */
    public User requireGroupMember(Long groupId) {
        User currentUser = getCurrentUser();
        if (!membershipRepository.existsByGroup_GroupIdAndUser_Id(groupId, currentUser.getId())) {
            throw new AccessDeniedException("You are not a member of this group");
        }
        return currentUser;
    }
}
