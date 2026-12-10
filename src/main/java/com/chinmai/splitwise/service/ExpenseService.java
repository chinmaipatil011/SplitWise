
package com.chinmai.splitwise.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chinmai.splitwise.dto.ExpenseRequest;
import com.chinmai.splitwise.dto.ExpenseResponse;
import com.chinmai.splitwise.dto.ExpenseUpdateRequest;
import com.chinmai.splitwise.entity.Expense;
import com.chinmai.splitwise.entity.ExpenseSplit;
import com.chinmai.splitwise.entity.Group;
import com.chinmai.splitwise.entity.User;
import com.chinmai.splitwise.exception.ResourceNotFoundException;
import com.chinmai.splitwise.repository.ExpenseRepository;
import com.chinmai.splitwise.repository.ExpenseSplitRepository;
import com.chinmai.splitwise.repository.GroupMembershipRepository;
import com.chinmai.splitwise.repository.GroupRepository;
import com.chinmai.splitwise.repository.UserRepository;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository expenseSplitRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final GroupMembershipRepository groupMembershipRepository;
    private final AuthorizationService authorizationService;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            ExpenseSplitRepository expenseSplitRepository,
            GroupRepository groupRepository,
            UserRepository userRepository,
            GroupMembershipRepository groupMembershipRepository,
            AuthorizationService authorizationService) {
        this.expenseRepository = expenseRepository;
        this.expenseSplitRepository = expenseSplitRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.groupMembershipRepository = groupMembershipRepository;
        this.authorizationService = authorizationService;
    }

    @Transactional
    public ExpenseResponse createExpense(ExpenseRequest request) {

        Group group = groupRepository.findById(request.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));

        authorizationService.requireGroupMember(group.getGroupId());

        User paidBy = userRepository.findById(request.getPaidByUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Payer not found"));

        if (!groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(
                group.getGroupId(), paidBy.getId())) {
            throw new IllegalArgumentException("Payer is not a member of this group");
        }

        List<User> splitMembers = resolveAndValidateSplitMembers(
                group.getGroupId(), request.getSplitBetweenUserIds());

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        Expense expense = new Expense();
        expense.setGroup(group);
        expense.setPaidBy(paidBy);
        expense.setAmount(amount);
        expense.setDescription(request.getDescription().trim());

        Expense savedExpense = expenseRepository.save(expense);
        List<ExpenseSplit> splits = buildEqualSplits(savedExpense, amount, splitMembers);
        expenseSplitRepository.saveAll(splits);

        return toResponse(savedExpense, splits);
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> getGroupExpenses(Long groupId) {
        if (!groupRepository.existsById(groupId)) {
            throw new ResourceNotFoundException("Group not found");
        }

        authorizationService.requireGroupMember(groupId);

        List<Expense> expenses = expenseRepository.findAllByGroup_GroupId(groupId);
        return expenses.stream()
                .map(expense -> toResponse(
                        expense,
                        expenseSplitRepository.findAllByExpense_ExpenseId(expense.getExpenseId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getExpenseById(Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));

        authorizationService.requireGroupMember(expense.getGroup().getGroupId());

        List<ExpenseSplit> splits = expenseSplitRepository.findAllByExpense_ExpenseId(expenseId);
        return toResponse(expense, splits);
    }

    @Transactional
    public void deleteExpense(Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));

        authorizationService.requireGroupMember(expense.getGroup().getGroupId());

        List<ExpenseSplit> splits = expenseSplitRepository.findAllByExpense_ExpenseId(expenseId);
        expenseSplitRepository.deleteAll(splits);
        expenseRepository.delete(expense);
    }

    @Transactional
    public ExpenseResponse updateExpense(Long expenseId, ExpenseUpdateRequest request) {

        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));

        Long groupId = expense.getGroup().getGroupId();
        authorizationService.requireGroupMember(groupId);

        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        if (request.getDescription() == null || request.getDescription().isBlank()) {
            throw new IllegalArgumentException("Description cannot be empty");
        }

        if (request.getPaidByUserId() != null) {
            User newPayer = userRepository.findById(request.getPaidByUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payer not found"));
            if (!groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(groupId, newPayer.getId())) {
                throw new IllegalArgumentException("Payer is not a member of this group");
            }
            expense.setPaidBy(newPayer);
        }

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        List<ExpenseSplit> existingSplits = expenseSplitRepository.findAllByExpense_ExpenseId(expenseId);

        List<ExpenseSplit> updatedSplits;
        if (request.getSplitBetweenUserIds() != null && !request.getSplitBetweenUserIds().isEmpty()) {
            List<User> splitMembers = resolveAndValidateSplitMembers(
                    groupId, request.getSplitBetweenUserIds());
            expenseSplitRepository.deleteAll(existingSplits);
            updatedSplits = buildEqualSplits(expense, amount, splitMembers);
        } else {
            if (existingSplits.isEmpty()) {
                throw new IllegalArgumentException("Expense has no splits");
            }
            reallocateEqualSplits(existingSplits, amount);
            updatedSplits = existingSplits;
        }

        expense.setAmount(amount);
        expense.setDescription(request.getDescription().trim());

        expenseSplitRepository.saveAll(updatedSplits);
        Expense updatedExpense = expenseRepository.save(expense);

        return toResponse(updatedExpense, updatedSplits);
    }

    private List<User> resolveAndValidateSplitMembers(Long groupId, List<Long> memberIds) {
        if (memberIds == null || memberIds.isEmpty()) {
            throw new IllegalArgumentException("At least one member is required for the split");
        }
        if (new HashSet<>(memberIds).size() != memberIds.size()) {
            throw new IllegalArgumentException("Duplicate members in split");
        }
        List<User> members = new ArrayList<>(memberIds.size());
        for (Long memberId : memberIds) {
            if (!groupMembershipRepository.existsByGroup_GroupIdAndUser_Id(groupId, memberId)) {
                throw new IllegalArgumentException("A split member is not in this group");
            }
            User member = userRepository.findById(memberId)
                    .orElseThrow(() -> new ResourceNotFoundException("Split member not found"));
            members.add(member);
        }
        return members;
    }

    private List<ExpenseSplit> buildEqualSplits(Expense expense, BigDecimal amount, List<User> members) {
        List<ExpenseSplit> splits = new ArrayList<>(members.size());
        for (User member : members) {
            ExpenseSplit split = new ExpenseSplit();
            split.setExpense(expense);
            split.setUser(member);
            splits.add(split);
        }
        reallocateEqualSplits(splits, amount);
        return splits;
    }

    private void reallocateEqualSplits(List<ExpenseSplit> splits, BigDecimal amount) {
        BigDecimal baseShare = amount.divide(
                BigDecimal.valueOf(splits.size()), 2, RoundingMode.DOWN);
        BigDecimal allocated = BigDecimal.ZERO;

        for (int i = 0; i < splits.size(); i++) {
            BigDecimal share;
            if (i == splits.size() - 1) {
                share = amount.subtract(allocated);
            } else {
                share = baseShare;
                allocated = allocated.add(share);
            }
            splits.get(i).setOwedAmount(share);
        }
    }

    private ExpenseResponse toResponse(Expense expense, List<ExpenseSplit> splits) {
        List<Long> splitUserIds = splits.stream()
                .map(split -> split.getUser().getId())
                .toList();
        return new ExpenseResponse(
                expense.getExpenseId(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getPaidBy().getName(),
                expense.getPaidBy().getId(),
                splitUserIds
        );
    }
}

