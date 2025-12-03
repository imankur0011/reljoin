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
        basePackages = "com.adbs.reljoin.delivery.repo",
        entityManagerFactoryRef = "deliveryEntityManager",
        transactionManagerRef = "deliveryTxManager"
)
public class DeliveryNodeConfig {

    @Value("${delivery.datasource.url}")
    private String url;

    @Value("${delivery.datasource.username}")
    private String username;

    @Value("${delivery.datasource.password}")
    private String password;

    @Bean(name = "deliveryDataSource")
    public DataSource deliveryDataSource() {
        return DataSourceBuilder.create()
                .driverClassName("org.postgresql.Driver")
                .url(url)
                .username(username)
                .password(password)
                .build();
    }

    @Bean(name = "deliveryEntityManager")
    public LocalContainerEntityManagerFactoryBean deliveryEntityManager(
            @Qualifier("deliveryDataSource") DataSource ds) {

        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(ds);
        em.setPackagesToScan("com.adbs.reljoin.delivery.entity");

        HibernateJpaVendorAdapter vendor = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendor);

        Map<String, Object> props = new HashMap<>();
        props.put("hibernate.hbm2ddl.auto", "create");

        em.setJpaPropertyMap(props);
        return em;
    }

    @Bean(name = "deliveryTxManager")
    public PlatformTransactionManager deliveryTxManager(
            @Qualifier("deliveryEntityManager") LocalContainerEntityManagerFactoryBean emf) {
        return new JpaTransactionManager(emf.getObject());
    }
}