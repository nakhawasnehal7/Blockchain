package com.example.certificates.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chain")
public record ChainProperties(
        String rpcUrl,
        long chainId,
        String contractAddress,
        String adminPrivateKey,
        String issuerPrivateKey) {
}
