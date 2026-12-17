package com.paylink.payments.adapter;

import com.paylink.payments.FeePort;
import com.paylink.payments.FraudPort;
import com.paylink.payments.ServiceRulesPort;
import com.paylink.payments.WalletPort;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Database-backed ports, used until the accounts, fees and fraud modules provide their own. */
@Configuration
@ConditionalOnProperty(name = "paylink.payments.enabled", havingValue = "true")
public class DemoPortsConfig {

    @Bean
    @ConditionalOnMissingBean(WalletPort.class)
    public WalletPort walletPort(JdbcTemplate jdbc, PlatformTransactionManager tm) {
        return new JdbcWalletPort(jdbc, new TransactionTemplate(tm));
    }

    @Bean
    @ConditionalOnMissingBean(FeePort.class)
    public FeePort feePort(JdbcTemplate jdbc,
                           @Value("${paylink.fees.default:2.50}") BigDecimal defaultFee) {
        return new JdbcFeePort(jdbc, defaultFee);
    }

    @Bean
    @ConditionalOnMissingBean(FraudPort.class)
    public FraudPort fraudPort(JdbcTemplate jdbc,
                               @Value("${paylink.fraud.daily-basic:5000}") BigDecimal basic,
                               @Value("${paylink.fraud.daily-verified:20000}") BigDecimal verified) {
        return new ChainFraudPort(List.of(
                new ChainFraudPort.BlockedAccountRule(jdbc),
                new ChainFraudPort.DailyLimitRule(jdbc, basic, verified)));
    }

    @Bean
    @ConditionalOnMissingBean(ServiceRulesPort.class)
    public ServiceRulesPort serviceRulesPort(JdbcTemplate jdbc) {
        return new JdbcServiceRulesPort(jdbc);
    }
}