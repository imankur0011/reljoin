package com.adbs.reljoin.transactions.repo;

import com.adbs.reljoin.transactions.entity.TransactionInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TransactionInfoRepository extends JpaRepository<TransactionInfo, Long> {

}