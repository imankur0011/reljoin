package com.adbs.reljoin.transactions.entity;

import com.vladmihalcea.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "transaction_info", schema = "transactions_node")
@Getter @Setter
public class TransactionInfo {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long transactionId;

    private Long customerId;
    private String customerName;

    @Type(JsonBinaryType.class)
    @Column(columnDefinition = "jsonb")
    private List<String> productList;  // JSON as List or Map

    private Double amount;

    private String deviceType;

    private LocalDateTime timestamp = LocalDateTime.now();
}

