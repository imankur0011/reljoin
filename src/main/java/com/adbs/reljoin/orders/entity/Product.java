package com.adbs.reljoin.orders.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "products", schema = "orders_node")
@Getter @Setter
public class Product {

    @Id
    private Long productId;

    private String productName;
    private String supplier;
    private Double price;
}

