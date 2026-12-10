package com.chinmai.splitwise.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import com.chinmai.splitwise.dto.ExpenseRequest;
import com.chinmai.splitwise.dto.ExpenseResponse;
import com.chinmai.splitwise.dto.ExpenseUpdateRequest;
import com.chinmai.splitwise.entity.Expense;
import com.chinmai.splitwise.entity.ExpenseSplit;
import com.chinmai.splitwise.entity.Group;
import com.chinmai.splitwise.entity.User;
import com.chinmai.splitwise.repository.ExpenseRepository;
import com.chinmai.splitwise.repository.ExpenseSplitRepository;
import com.chinmai.splitwise.repository.GroupMembershipRepository;
import com.chinmai.splitwise.repository.GroupRepository;
import com.chinmai.splitwise.repository.UserRepository;

class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private ExpenseSplitRepository expenseSplitRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private GroupMembershipRepository groupMembershipRepository;
    @Mock
    private AuthorizationService authorizationService;

    private ExpenseService expenseService;

    private Group group;
    private User alice;
    private User bob;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        expenseService = new ExpenseService(
                expenseRepository,
                expenseSplitRepository,
                groupRepository,
                userRepository,
                groupMembershipRepository,
                authorizationService);

        group = new Group();
        ReflectionTestUtils.setField(group, "groupId", 10L);
        group.setName("Trip");

        alice = new User();
        ReflectionTestUtils.setField(alice, "id", 1L);
        alice.setName("Alice");
        alice.setEmail("alice@example.com");

        bob = new User();
        ReflectionTestUtils.setField(bob, "id", 2L);
        bob.setName("Bob");
        bob.setEmail("bob@example.com");
    }

    @Test
    void createExpense_RoundsAmountConsistentWithSplits() {
        ExpenseRequest req = new ExpenseRequest();
        req.setGroupId(10L);
        req.setPaidByUserId(1L);
        req.setAmount(new BigDecimal("100.005"));
        req.setDescription("  Dinner  ");
        req.setSplitBetweenUserIds(List.of(1L, 2L));

        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(authorizationService.requireGroupMember(10L)).thenReturn(alice);
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(10L, 1L)).thenReturn(true);
        when(groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(10L, 2L)).thenReturn(true);
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "expenseId", 99L);
            return e;
        });

        ExpenseResponse res = expenseService.createExpense(req);

        assertEquals(new BigDecimal("100.01"), res.getAmount());
        assertEquals("Dinner", res.getDescription());
        assertEquals(1L, res.getPaidByUserId());
        assertEquals(List.of(1L, 2L), res.getSplitBetweenUserIds());
    }

    @Test
    void updateExpense_UpdatesPayerAndSplitsWhenProvided() {
        Expense existing = new Expense();
        ReflectionTestUtils.setField(existing, "expenseId", 5L);
        existing.setGroup(group);
        existing.setPaidBy(alice);
        existing.setAmount(new BigDecimal("50.00"));
        existing.setDescription("Old");

        ExpenseSplit oldSplit = new ExpenseSplit();
        oldSplit.setExpense(existing);
        oldSplit.setUser(alice);
        oldSplit.setOwedAmount(new BigDecimal("50.00"));

        ExpenseUpdateRequest req = new ExpenseUpdateRequest();
        req.setPaidByUserId(2L);
        req.setAmount(new BigDecimal("80.00"));
        req.setDescription("Updated");
        req.setSplitBetweenUserIds(List.of(1L, 2L));

        when(expenseRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(authorizationService.requireGroupMember(10L)).thenReturn(alice);
        when(userRepository.findById(2L)).thenReturn(Optional.of(bob));
        when(userRepository.findById(1L)).thenReturn(Optional.of(alice));
        when(groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(10L, 2L)).thenReturn(true);
        when(groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(10L, 1L)).thenReturn(true);
        when(expenseSplitRepository.findAllByExpense_ExpenseId(5L)).thenReturn(List.of(oldSplit));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> inv.getArgument(0));

        ExpenseResponse res = expenseService.updateExpense(5L, req);

        verify(expenseSplitRepository).deleteAll(List.of(oldSplit));
        assertEquals(new BigDecimal("80.00"), res.getAmount());
        assertEquals("Updated", res.getDescription());
        assertEquals(2L, res.getPaidByUserId());
        assertEquals("Bob", res.getPaidByName());
        assertEquals(List.of(1L, 2L), res.getSplitBetweenUserIds());
    }

    @Test
    void getGroupExpenses_NonMemberThrowsAccessDenied() {
        when(groupRepository.existsById(10L)).thenReturn(true);
        when(authorizationService.requireGroupMember(10L))
                .thenThrow(new AccessDeniedException("You are not a member of this group"));

        assertThrows(AccessDeniedException.class, () -> expenseService.getGroupExpenses(10L));
    }
}
