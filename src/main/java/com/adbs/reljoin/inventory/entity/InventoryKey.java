package com.adbs.reljoin.inventory.entity;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
public class InventoryKey implements Serializable {
    private Long productId;
    private Long warehouseId;
}

