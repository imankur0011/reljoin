package com.adbs.reljoin.delivery.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "routes", schema = "delivery_node")
@Getter @Setter
public class Route {

    @Id
    private Long routeId;

    private String source;
    private String destination;
    private Integer distance;
    private Integer estimatedTime;
}
