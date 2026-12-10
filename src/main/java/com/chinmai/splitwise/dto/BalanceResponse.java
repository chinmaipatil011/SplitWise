

package com.chinmai.splitwise.dto;

import java.math.BigDecimal;

public class BalanceResponse {

    private Long userId;
    private String userName;
    private BigDecimal netBalance;

    public BalanceResponse(Long userId, String userName, BigDecimal netBalance) {
        this.userId = userId;
        this.userName = userName;
        this.netBalance = netBalance;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public BigDecimal getNetBalance() {
        return netBalance;
    }
}
