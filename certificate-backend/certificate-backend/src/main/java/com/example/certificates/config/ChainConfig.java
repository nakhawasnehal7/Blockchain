package com.example.certificates.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;

@Configuration
public class ChainConfig {

    @Bean(destroyMethod = "shutdown")
    public Web3j web3j(ChainProperties props) {
        return Web3j.build(new HttpService(props.rpcUrl()));
    }
}
