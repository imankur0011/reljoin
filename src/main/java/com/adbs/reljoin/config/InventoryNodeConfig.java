package com.adbs.reljoin.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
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
        basePackages = "com.adbs.reljoin.inventory.repo",
        entityManagerFactoryRef = "inventoryEntityManager",
        transactionManagerRef = "inventoryTxManager"
)
public class InventoryNodeConfig {

    @Value("${inventory.datasource.url}")
    private String url;

    @Value("${inventory.datasource.username}")
    private String username;

    @Value("${inventory.datasource.password}")
    private String password;

    @Bean(name = "inventoryDataSource")
    public DataSource inventoryDataSource() {
        return DataSourceBuilder.create()
                .driverClassName("org.postgresql.Driver")
                .url(url)
                .username(username)
                .password(password)
                .build();
    }

    @Bean(name = "inventoryEntityManager")
    public LocalContainerEntityManagerFactoryBean inventoryEntityManager(
            @Qualifier("inventoryDataSource") DataSource ds) {

        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(ds);
        em.setPackagesToScan("com.adbs.reljoin.inventory.entity");

        HibernateJpaVendorAdapter vendor = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendor);

        Map<String, Object> props = new HashMap<>();
        props.put("hibernate.hbm2ddl.auto", "create");

        em.setJpaPropertyMap(props);
        return em;
    }

    @Bean(name = "inventoryTxManager")
    public PlatformTransactionManager inventoryTxManager(
            @Qualifier("inventoryEntityManager") LocalContainerEntityManagerFactoryBean emf) {
        return new JpaTransactionManager(emf.getObject());
    }
}