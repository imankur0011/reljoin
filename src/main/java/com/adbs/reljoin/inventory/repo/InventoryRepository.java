package com.adbs.reljoin.inventory.repo;

import com.adbs.reljoin.inventory.entity.Inventory;
import com.adbs.reljoin.inventory.entity.InventoryKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InventoryRepository extends JpaRepository<Inventory, InventoryKey> {

}