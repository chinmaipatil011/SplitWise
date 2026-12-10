package com.chinmai.splitwise.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.chinmai.splitwise.entity.Settlement;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {
    
List<Settlement> findAllByGroup_GroupId(Long groupId);

}