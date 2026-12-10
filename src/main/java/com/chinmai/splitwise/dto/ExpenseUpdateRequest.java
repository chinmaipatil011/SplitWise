
package com.chinmai.splitwise.dto;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class ExpenseUpdateRequest {

    private Long paidByUserId;

    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal amount;

    @NotBlank
    private String description;

    private List<Long> splitBetweenUserIds;

    public Long getPaidByUserId() {
        return paidByUserId;
    }

    public void setPaidByUserId(Long paidByUserId) {
        this.paidByUserId = paidByUserId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<Long> getSplitBetweenUserIds() {
        return splitBetweenUserIds;
    }

    public void setSplitBetweenUserIds(List<Long> splitBetweenUserIds) {
        this.splitBetweenUserIds = splitBetweenUserIds;
    }
}
