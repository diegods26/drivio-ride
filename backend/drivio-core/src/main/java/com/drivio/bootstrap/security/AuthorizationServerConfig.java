package com.drivio.bootstrap.security;

import com.drivio.iam.infrastructure.security.DrivioUserPrincipal;
import com.drivio.iam.infrastructure.security.oauth2.DrivioJwtTokenCustomizer;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.drivio.iam.infrastructure.security.oauth2.PublicClientRefreshTokenAuthenticationConverter;
import com.drivio.iam.infrastructure.security.oauth2.PublicClientRefreshTokenAuthenticationProvider;
import com.drivio.iam.infrastructure.security.oauth2.PublicClientRefreshTokenGenerator;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.token.DelegatingOAuth2TokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2RefreshTokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.oauth2.server.authorization.client.JdbcRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.SecureRandom;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Configuration
public class AuthorizationServerConfig {

    private static final String PASSENGER_CLIENT_ID = "drivio-passenger-mobile";
    private static final String DRIVER_CLIENT_ID = "drivio-driver-mobile";

    @Bean
    @Order(1)
    public SecurityFilterChain authorizationServerSecurityFilterChain(
            HttpSecurity http,
            OAuth2TokenGenerator<?> tokenGenerator,
            RegisteredClientRepository registeredClientRepository,
            OAuth2AuthorizationService authorizationService
    ) throws Exception {
        PublicClientRefreshTokenAuthenticationConverter refreshTokenAuthenticationConverter =
                new PublicClientRefreshTokenAuthenticationConverter();

        http
                .oauth2AuthorizationServer(authorizationServer -> {
                    http.securityMatcher(authorizationServer.getEndpointsMatcher());
                    authorizationServer.tokenGenerator(tokenGenerator);
                    authorizationServer.clientAuthentication(clientAuthentication -> {
                        clientAuthentication.authenticationConverters(converters ->
                                converters.add(0, refreshTokenAuthenticationConverter)
                        );
                        clientAuthentication.authenticationProviders(providers ->
                                providers.add(0, new PublicClientRefreshTokenAuthenticationProvider(
                                        registeredClientRepository, authorizationService
                                ))
                        );
                    });
                })
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions.defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/login"),
                        new MediaTypeRequestMatcher(MediaType.TEXT_HTML)));

        return http.build();
    }

    @Bean
    public RegisteredClientRepository registeredClientRepository(JdbcTemplate jdbcTemplate) {
        return new JdbcRegisteredClientRepository(jdbcTemplate);
    }


    @Bean
    public OAuth2TokenGenerator<?> authorizationServerTokenGenerator(
            JWKSource<SecurityContext> jwkSource,
            Clock clock,
            DrivioJwtTokenCustomizer jwtTokenCustomizer
    )
    {
        JwtGenerator jwtGenerator = new JwtGenerator(
                new NimbusJwtEncoder(jwkSource)
        );

        jwtGenerator.setJwtCustomizer(jwtTokenCustomizer);

        PublicClientRefreshTokenGenerator publicClientRefreshTokenGenerator =
                new PublicClientRefreshTokenGenerator(new SecureRandom(), clock);

        return new DelegatingOAuth2TokenGenerator(
                jwtGenerator,
                publicClientRefreshTokenGenerator,
                new OAuth2RefreshTokenGenerator()
        );
    }


    @Bean
    public ApplicationRunner registerMobileOAuth2Clients(
            RegisteredClientRepository repository,
            @Value("${drivio.oauth2.clients.passenger.redirect-uri:drivio-passenger://oauth/callback}") String passengerRedirectUri,
            @Value("${drivio.oauth2.clients.driver.redirect-uri:drivio-driver://oauth/callback}") String driverRedirectUri
    ) {
        return args -> {
            registerClientIfAbsent(repository, createMobileClient(PASSENGER_CLIENT_ID, "Drivio Passenger", passengerRedirectUri));
            registerClientIfAbsent(repository, createMobileClient(DRIVER_CLIENT_ID, "Drivio Driver", driverRedirectUri));
        };
    }

    @Bean
    public OAuth2AuthorizationService authorizationService(
            JdbcTemplate jdbcTemplate,
            RegisteredClientRepository registeredClientRepository
    ) {
        JsonMapper jsonMapper = JsonMapper.builder()
                .addModules(SecurityJacksonModules.getModules(
                        AuthorizationServerConfig.class.getClassLoader(),
                        BasicPolymorphicTypeValidator.builder()
                                .allowIfSubType(DrivioUserPrincipal.class)
                                .allowIfSubType("java.util.ImmutableCollections$")
                ))
                .build();

        JdbcOAuth2AuthorizationService service =
                new JdbcOAuth2AuthorizationService(
                        jdbcTemplate,
                        registeredClientRepository
                );

        service.setAuthorizationRowMapper(
                new JdbcOAuth2AuthorizationService.JsonMapperOAuth2AuthorizationRowMapper(
                        registeredClientRepository,
                        jsonMapper
                )
        );

        service.setAuthorizationParametersMapper(
                new JdbcOAuth2AuthorizationService.JsonMapperOAuth2AuthorizationParametersMapper(
                        jsonMapper
                )
        );

        return service;
    }

    @Bean
    public JWKSource<SecurityContext> jwkSource(
            ResourceLoader resourceLoader,
            @Value("${drivio.security.jwt.private-key-location:}") String privateKeyLocation,
            @Value("${drivio.security.jwt.public-key-location:}") String publicKeyLocation
    ) {
        if (privateKeyLocation.isBlank() || publicKeyLocation.isBlank()) {
            throw new IllegalStateException(
                    "RSA key locations must be configured using DRIVIO_JWT_PRIVATE_KEY_LOCATION and DRIVIO_JWT_PUBLIC_KEY_LOCATION"
            );
        }

        try {
            RSAPrivateKey privateKey = readPrivateKey(resourceLoader.getResource(privateKeyLocation));
            RSAPublicKey publicKey = readPublicKey(resourceLoader.getResource(publicKeyLocation));
            validateKeyPair(privateKey, publicKey);

            RSAKey rsaKey = new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyUse(KeyUse.SIGNATURE)
                    .keyID(createStableKeyId(publicKey))
                    .build();

            return new ImmutableJWKSet<>(new JWKSet(rsaKey));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load configured RSA signing keys", exception);
        }
    }

    @Bean
    public JwtDecoder jwtDecoder(JWKSource<SecurityContext> jwkSource) {
        return OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource);
    }

    @Bean
    public AuthorizationServerSettings authorizationServerSettings(
            @Value("${drivio.security.issuer}") String issuer
    ) {
        if (issuer.isBlank()) {
            throw new IllegalStateException("DRIVIO_SECURITY_ISSUER must be configured");
        }
        return AuthorizationServerSettings.builder().issuer(issuer).build();
    }

    private static RegisteredClient createMobileClient(String clientId, String clientName, String redirectUri) {
        return RegisteredClient.withId(UUID.nameUUIDFromBytes(clientId.getBytes(StandardCharsets.UTF_8)).toString())
                .clientId(clientId)
                .clientIdIssuedAt(Instant.now())
                .clientName(clientName)
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri(redirectUri)
                .scope("api.read")
                .scope("api.write")
                .clientSettings(ClientSettings.builder()
                        .requireProofKey(true)
                        .requireAuthorizationConsent(false)
                        .build())
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(Duration.ofMinutes(15))
                        .refreshTokenTimeToLive(Duration.ofDays(30))
                        .reuseRefreshTokens(false)
                        .build())
                .build();
    }

    private static void registerClientIfAbsent(RegisteredClientRepository repository, RegisteredClient client) {
        if (repository.findByClientId(client.getClientId()) != null) {
            return;
        }

        try {
            repository.save(client);
        } catch (DuplicateKeyException concurrentRegistration) {
            if (repository.findByClientId(client.getClientId()) == null) {
                throw concurrentRegistration;
            }
        }
    }

    private static RSAPrivateKey readPrivateKey(Resource resource) throws Exception {
        String pem = readPem(resource);
        byte[] encoded = Base64.getDecoder().decode(stripPem(pem, "PRIVATE KEY"));
        return (RSAPrivateKey) KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(encoded));
    }

    private static RSAPublicKey readPublicKey(Resource resource) throws Exception {
        String pem = readPem(resource);
        byte[] encoded = Base64.getDecoder().decode(stripPem(pem, "PUBLIC KEY"));
        return (RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(encoded));
    }

    private static String readPem(Resource resource) throws Exception {
        try (InputStream inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.US_ASCII);
        }
    }

    private static String stripPem(String pem, String type) {
        return pem.replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s", "");
    }

    private static void validateKeyPair(RSAPrivateKey privateKey, RSAPublicKey publicKey) throws Exception {
        byte[] challenge = "drivio-rsa-key-pair-validation".getBytes(StandardCharsets.US_ASCII);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(challenge);
        byte[] signature = signer.sign();

        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(publicKey);
        verifier.update(challenge);
        if (!verifier.verify(signature)) {
            throw new IllegalArgumentException("Configured RSA public and private keys do not match");
        }
    }

    private static String createStableKeyId(RSAPublicKey publicKey) throws Exception {
        byte[] fingerprint = MessageDigest.getInstance("SHA-256").digest(publicKey.getEncoded());
        return "drivio-" + Base64.getUrlEncoder().withoutPadding().encodeToString(fingerprint).substring(0, 16);
    }
}
