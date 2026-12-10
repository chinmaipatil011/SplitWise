package com.chinmai.splitwise.dto;

import java.math.BigDecimal;
import java.util.List;

public class ExpenseResponse {

    private Long expenseId;
    private String description;
    private BigDecimal amount;
    private String paidByName;
    private Long paidByUserId;
    private List<Long> splitBetweenUserIds;

    public ExpenseResponse(Long expenseId, String description,
                           BigDecimal amount, String paidByName) {
        this.expenseId = expenseId;
        this.description = description;
        this.amount = amount;
        this.paidByName = paidByName;
    }

    public ExpenseResponse(Long expenseId, String description, BigDecimal amount,
                           String paidByName, Long paidByUserId, List<Long> splitBetweenUserIds) {
        this.expenseId = expenseId;
        this.description = description;
        this.amount = amount;
        this.paidByName = paidByName;
        this.paidByUserId = paidByUserId;
        this.splitBetweenUserIds = splitBetweenUserIds;
    }

    public Long getExpenseId() {
        return expenseId;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getPaidByName() {
        return paidByName;
    }

    public Long getPaidByUserId() {
        return paidByUserId;
    }

    public List<Long> getSplitBetweenUserIds() {
        return splitBetweenUserIds;
    }
}