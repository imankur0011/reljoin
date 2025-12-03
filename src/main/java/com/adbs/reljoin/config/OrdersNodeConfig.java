package com.adbs.reljoin.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableJpaRepositories(
        basePackages = "com.adbs.reljoin.orders.repo",
        entityManagerFactoryRef = "ordersEntityManager",
        transactionManagerRef = "ordersTxManager"
)
public class OrdersNodeConfig {

    @Value("${orders.datasource.url}")
    private String url;

    @Value("${orders.datasource.username}")
    private String username;

    @Value("${orders.datasource.password}")
    private String password;

    @Bean(name = "ordersDataSource")
    @Primary
    public DataSource ordersDataSource() {
        return DataSourceBuilder.create()
                .driverClassName("org.postgresql.Driver")
                .url(url)
                .username(username)
                .password(password)
                .build();
    }

    @Bean(name = "ordersEntityManager")
    @Primary
    public LocalContainerEntityManagerFactoryBean ordersEntityManager(
            @Qualifier("ordersDataSource") DataSource ds) {

        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(ds);
        em.setPackagesToScan("com.adbs.reljoin.orders.entity");

        HibernateJpaVendorAdapter vendor = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendor);

        Map<String, Object> props = new HashMap<>();
        props.put("hibernate.hbm2ddl.auto", "create");

        em.setJpaPropertyMap(props);
        return em;
    }

    @Bean(name = "ordersTxManager")
    @Primary
    public PlatformTransactionManager ordersTxManager(
            @Qualifier("ordersEntityManager") LocalContainerEntityManagerFactoryBean emf) {
        return new JpaTransactionManager(emf.getObject());
    }
}