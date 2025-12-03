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
        basePackages = "com.adbs.reljoin.transactions.repo",
        entityManagerFactoryRef = "transactionsEntityManager",
        transactionManagerRef = "transactionsTxManager"
)
public class TransactionsNodeConfig {

    @Value("${transactions.datasource.url}")
    private String url;

    @Value("${transactions.datasource.username}")
    private String username;

    @Value("${transactions.datasource.password}")
    private String password;

    @Bean(name = "transactionsDataSource")
    public DataSource transactionsDataSource() {
        return DataSourceBuilder.create()
                .driverClassName("org.postgresql.Driver")
                .url(url)
                .username(username)
                .password(password)
                .build();
    }

    @Bean(name = "transactionsEntityManager")
    public LocalContainerEntityManagerFactoryBean transactionsEntityManager(
            @Qualifier("transactionsDataSource") DataSource ds) {

        LocalContainerEntityManagerFactoryBean em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(ds);
        em.setPackagesToScan("com.adbs.reljoin.transactions.entity");

        HibernateJpaVendorAdapter vendor = new HibernateJpaVendorAdapter();
        em.setJpaVendorAdapter(vendor);

        Map<String, Object> props = new HashMap<>();
        props.put("hibernate.hbm2ddl.auto", "create");

        em.setJpaPropertyMap(props);
        return em;
    }

    @Bean(name = "transactionsTxManager")
    public PlatformTransactionManager transactionsTxManager(
            @Qualifier("transactionsEntityManager") LocalContainerEntityManagerFactoryBean emf) {
        return new JpaTransactionManager(emf.getObject());
    }
}