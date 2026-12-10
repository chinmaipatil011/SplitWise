package com.chinmai.splitwise.service;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chinmai.splitwise.dto.GroupRequest;
import com.chinmai.splitwise.dto.GroupResponse;
import com.chinmai.splitwise.entity.Group;
import com.chinmai.splitwise.entity.GroupMembership;
import com.chinmai.splitwise.entity.User;
import com.chinmai.splitwise.exception.ResourceNotFoundException;
import com.chinmai.splitwise.repository.GroupMembershipRepository;
import com.chinmai.splitwise.repository.GroupRepository;
import com.chinmai.splitwise.repository.UserRepository;

@Service
public class GroupService {

    private final GroupRepository groupRepository;
    private final GroupMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;

    public GroupService(
            GroupRepository groupRepository,
            GroupMembershipRepository membershipRepository,
            UserRepository userRepository,
            AuthorizationService authorizationService) {
        this.groupRepository = groupRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional
    public GroupResponse createGroup(GroupRequest request, Long creatorUserId) {

        User currentUser = authorizationService.getCurrentUser();
        if (!currentUser.getId().equals(creatorUserId)) {
            throw new AccessDeniedException("Cannot create a group on behalf of another user");
        }

        User creator = userRepository.findById(creatorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Group group = new Group();
        group.setName(request.getName().trim());
        group.setCreatedBy(creator);

        Group savedGroup = groupRepository.save(group);

        GroupMembership membership = new GroupMembership();
        membership.setGroup(savedGroup);
        membership.setUser(creator);

        membershipRepository.save(membership);

        return new GroupResponse(
                savedGroup.getGroupId(),
                savedGroup.getName(),
                creator.getName()
        );
    }

    @Transactional
    public void addMember(Long groupId, Long userId) {

        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));

        authorizationService.requireGroupMember(group.getGroupId());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean alreadyMember =
                membershipRepository.existsByGroup_GroupIdAndUser_Id(groupId, userId);

        if (alreadyMember) {
            throw new IllegalArgumentException("User is already a member of this group");
        }

        GroupMembership membership = new GroupMembership();
        membership.setGroup(group);
        membership.setUser(user);

        membershipRepository.save(membership);
    }

    @Transactional(readOnly = true)
    public List<GroupResponse> getMyGroups() {
        User currentUser = authorizationService.getCurrentUser();

        return membershipRepository.findAllByUser_Id(currentUser.getId())
                .stream()
                .map(membership -> {
                    Group group = membership.getGroup();
                    return new GroupResponse(
                            group.getGroupId(),
                            group.getName(),
                            group.getCreatedBy().getName()
                    );
                })
                .toList();
    }
}
