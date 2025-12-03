package com.adbs.reljoin.inventory.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "warehouses", schema = "inventory_node")
@Getter @Setter
public class Warehouse {

    @Id
    private Long warehouseId;

    private String location;
    private Integer capacity;
    private String managerName;
}

