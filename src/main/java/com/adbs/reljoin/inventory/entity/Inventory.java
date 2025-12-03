package com.adbs.reljoin.inventory.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "inventory", schema = "inventory_node")
@Getter @Setter
@IdClass(InventoryKey.class)
public class Inventory {

    @Id
    private Long productId;

    @Id
    private Long warehouseId;

    private Integer availableQty;

    private LocalDateTime lastUpdated = LocalDateTime.now();
}

