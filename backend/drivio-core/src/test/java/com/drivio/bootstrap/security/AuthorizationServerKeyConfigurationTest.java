package com.drivio.bootstrap.security;

import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKMatcher;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.KeyType;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AuthorizationServerKeyConfigurationTest {

    @Autowired
    private JWKSource<SecurityContext> jwkSource;

    @Test
    void shouldExposeTheSameSigningKeyIdAcrossRepeatedReads() throws Exception {
        JWKSelector selector = new JWKSelector(new JWKMatcher.Builder()
                .keyType(KeyType.RSA)
                .keyUse(KeyUse.SIGNATURE)
                .build());

        List<JWK> firstRead = jwkSource.get(selector, null);
        List<JWK> secondRead = jwkSource.get(selector, null);

        assertThat(firstRead).hasSize(1);
        assertThat(secondRead).hasSize(1);
        assertThat(firstRead.getFirst().getKeyID())
                .isNotBlank()
                .isEqualTo(secondRead.getFirst().getKeyID());
    }
}
