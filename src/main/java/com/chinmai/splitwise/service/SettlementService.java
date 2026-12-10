package com.chinmai.splitwise.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.chinmai.splitwise.dto.BalanceResponse;
import com.chinmai.splitwise.dto.SettlementRequest;
import com.chinmai.splitwise.entity.Settlement;
import com.chinmai.splitwise.exception.ResourceNotFoundException;
import com.chinmai.splitwise.repository.GroupMembershipRepository;
import com.chinmai.splitwise.repository.GroupRepository;
import com.chinmai.splitwise.repository.SettlementRepository;
import com.chinmai.splitwise.repository.UserRepository;

@Service
public class SettlementService {

    private final SettlementRepository settlementRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final GroupMembershipRepository membershipRepository;
    private final BalanceService balanceService;
    private final AuthorizationService authorizationService;

    public SettlementService(
            SettlementRepository settlementRepository,
            GroupRepository groupRepository,
            UserRepository userRepository,
            GroupMembershipRepository membershipRepository,
            BalanceService balanceService,
            AuthorizationService authorizationService) {
        this.settlementRepository = settlementRepository;
        this.groupRepository = groupRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.balanceService = balanceService;
        this.authorizationService = authorizationService;
    }

    @Transactional
    public Settlement createSettlement(SettlementRequest request) {

        var group = groupRepository.findById(request.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Group not found"));

        authorizationService.requireGroupMember(group.getGroupId());

        var payer = userRepository.findById(request.getPaidByUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Payer not found"));

        var receiver = userRepository.findById(request.getPaidToUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found"));

        if (payer.getId().equals(receiver.getId())) {
            throw new IllegalArgumentException("Users must be different");
        }

        if (!membershipRepository.existsByGroup_GroupIdAndUser_Id(
                group.getGroupId(), payer.getId())
                || !membershipRepository.existsByGroup_GroupIdAndUser_Id(
                group.getGroupId(), receiver.getId())) {
            throw new IllegalArgumentException("Both users must belong to the group");
        }

        List<BalanceResponse> balances =
                balanceService.getBalances(group.getGroupId());

        BigDecimal payerBalance = balances.stream()
                .filter(b -> b.getUserId().equals(payer.getId()))
                .map(BalanceResponse::getNetBalance)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        BigDecimal receiverBalance = balances.stream()
                .filter(b -> b.getUserId().equals(receiver.getId()))
                .map(BalanceResponse::getNetBalance)
                .findFirst()
                .orElse(BigDecimal.ZERO);

        if (payerBalance.compareTo(BigDecimal.ZERO) >= 0) {
            throw new IllegalArgumentException("Payer does not owe money");
        }

        if (receiverBalance.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Receiver is not owed money");
        }

        BigDecimal maxSettlement = payerBalance.negate()
                .min(receiverBalance);

        if (request.getAmount().compareTo(maxSettlement) > 0) {
            throw new IllegalArgumentException(
                    "Settlement exceeds the outstanding balances");
        }

        Settlement settlement = new Settlement();
        settlement.setGroup(group);
        settlement.setPaidBy(payer);
        settlement.setPaidTo(receiver);
        settlement.setAmount(request.getAmount());

        return settlementRepository.save(settlement);
    }
}
