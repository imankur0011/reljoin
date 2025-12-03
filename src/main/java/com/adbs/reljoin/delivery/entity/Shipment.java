package com.adbs.reljoin.delivery.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "shipments", schema = "delivery_node")
@Getter @Setter
public class Shipment {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long shipmentId;

    private Long orderId;

    private String status;

    private LocalDateTime dispatchedTime;

    private LocalDateTime deliveryTime;

    @ManyToOne
    @JoinColumn(name = "route_id")
    private Route route;
}
