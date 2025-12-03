package com.adbs.reljoin.service;

import com.adbs.reljoin.orders.entity.*;
import com.adbs.reljoin.orders.repo.*;

import com.adbs.reljoin.inventory.entity.*;
import com.adbs.reljoin.inventory.repo.*;

import com.adbs.reljoin.delivery.entity.*;
import com.adbs.reljoin.delivery.repo.*;

import com.adbs.reljoin.transactions.entity.*;
import com.adbs.reljoin.transactions.repo.*;

import com.github.javafaker.Faker;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DataGeneratorService {

    private final CustomerRepository customerRepo;
    private final OrderRepository orderRepo;
    private final OrderItemRepository orderItemRepo;
    private final ProductRepository productRepo;

    private final WarehouseRepository warehouseRepo;
    private final InventoryRepository inventoryRepo;

    private final TransactionInfoRepository transactionRepo;

    private final RouteRepository routeRepo;
    private final ShipmentRepository shipmentRepo;

    private final Faker faker = new Faker();
    private final Random random = new Random();

    public DataGeneratorService(CustomerRepository customerRepo,
                                OrderRepository orderRepo,
                                OrderItemRepository orderItemRepo,
                                ProductRepository productRepo,
                                WarehouseRepository warehouseRepo,
                                InventoryRepository inventoryRepo,
                                TransactionInfoRepository transactionRepo,
                                RouteRepository routeRepo,
                                ShipmentRepository shipmentRepo) {

        this.customerRepo = customerRepo;
        this.orderRepo = orderRepo;
        this.orderItemRepo = orderItemRepo;
        this.productRepo = productRepo;

        this.warehouseRepo = warehouseRepo;
        this.inventoryRepo = inventoryRepo;

        this.transactionRepo = transactionRepo;

        this.routeRepo = routeRepo;
        this.shipmentRepo = shipmentRepo;
    }


    @Transactional
    public void generate(int customerCount) {

        generateProducts();   // node1
        generateWarehouses(); // node2
        generateRoutes();     // node4

        for (int i = 0; i < customerCount; i++) {
            createCustomerGraph();
        }

        System.out.println("DATA GENERATION COMPLETED");
    }

    private void generateProducts() {
        if (productRepo.count() > 0) return;

        for (long id = 1; id <= 100; id++) {
            Product p = new Product();
            p.setProductId(id);
            p.setProductName(faker.commerce().productName());
            p.setSupplier(faker.company().name());
            p.setPrice((double) faker.number().numberBetween(100, 5000));
            productRepo.save(p);
        }

        System.out.println("✔ Products generated (100)");
    }

    private void createCustomerGraph() {

        Customer c = new Customer();
        c.setName(faker.name().fullName());
        c.setEmail(faker.internet().emailAddress());
        c.setPhone(faker.phoneNumber().cellPhone());
        customerRepo.save(c);

        int ordersCount = random.nextInt(3) + 1;

        for (int i = 0; i < ordersCount; i++) {

            Order order = new Order();
            order.setCustomer(c);
            order.setOrderDate(LocalDateTime.now());
            order.setStatus(faker.options().option("PENDING", "COMPLETED", "CANCELLED"));
            orderRepo.save(order);

            double total = 0;
            List<OrderItem> itemsForTransaction = new ArrayList<>();

            int itemCount = random.nextInt(3) + 1;

            for (int j = 0; j < itemCount; j++) {

                long productId = random.nextInt(100) + 1;
                Product product = productRepo.findById(productId).orElse(null);

                if (product == null) continue;

                int qty = random.nextInt(5) + 1;

                OrderItem item = new OrderItem();
                item.setOrder(order);
                item.setProductId(productId);
                item.setQuantity(qty);
                item.setPrice(product.getPrice());

                orderItemRepo.save(item);
                itemsForTransaction.add(item);

                total += qty * product.getPrice();

                updateInventory(productId);
            }

            order.setTotalAmount(total);
            orderRepo.save(order);

            generateShipment(order);
            generateTransaction(order, c, itemsForTransaction, total);
        }
    }


    private void generateWarehouses() {
        if (warehouseRepo.count() > 0) return;

        for (long id = 1; id <= 5; id++) {
            Warehouse w = new Warehouse();
            w.setWarehouseId(id);
            w.setLocation(faker.address().city());
            w.setCapacity(faker.number().numberBetween(1000, 20000));
            w.setManagerName(faker.name().fullName());

            warehouseRepo.save(w);
        }

        System.out.println("Warehouses generated (5)");
    }

    private void updateInventory(long productId) {

        long wid = random.nextInt(5) + 1;

        Inventory inv = new Inventory();
        inv.setProductId(productId);
        inv.setWarehouseId(wid);
        inv.setAvailableQty(random.nextInt(300) + 100);
        inv.setLastUpdated(LocalDateTime.now());

        inventoryRepo.save(inv);
    }

    private void generateRoutes() {
        if (routeRepo.count() > 0) return;

        for (long id = 1; id <= 5; id++) {
            Route r = new Route();
            r.setRouteId(id);
            r.setSource("WH-" + id);
            r.setDestination(faker.address().city());
            r.setDistance(faker.number().numberBetween(10, 500));
            r.setEstimatedTime(faker.number().numberBetween(20, 200));

            routeRepo.save(r);
        }

        System.out.println("✔ Routes generated (5)");
    }

    private void generateShipment(Order order) {

        long routeId = random.nextInt(5) + 1;

        Route route = routeRepo.findById(routeId).orElse(null);

        Shipment shipment = new Shipment();
        shipment.setOrderId(order.getOrderId());
        shipment.setRoute(route);
        shipment.setStatus("Shipped");
        shipment.setDispatchedTime(LocalDateTime.now());
        shipment.setDeliveryTime(LocalDateTime.now().plusDays(1));

        shipmentRepo.save(shipment);
    }

    private void generateTransaction(Order order,
                                     Customer customer,
                                     List<OrderItem> items,
                                     double total) {

        List<String> products = items.stream()
                .map(i -> productRepo.findById(i.getProductId())
                        .map(Product::getProductName)
                        .orElse("Unknown"))
                .collect(Collectors.toList());

        TransactionInfo tx = new TransactionInfo();
        tx.setCustomerId(customer.getCustomerId());
        tx.setCustomerName(customer.getName());
        tx.setAmount(total);
        tx.setDeviceType(faker.options().option("Android", "iOS", "Web"));
        tx.setProductList(products);
        tx.setTimestamp(LocalDateTime.now());

        transactionRepo.save(tx);
    }
}
