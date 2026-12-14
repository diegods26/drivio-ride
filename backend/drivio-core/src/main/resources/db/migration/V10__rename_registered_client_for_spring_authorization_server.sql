-- JdbcRegisteredClientRepository uses the Spring Authorization Server default
-- table name: oauth2_registered_client.
-- V9 created this table as registered_client, so rename it without losing data.
ALTER TABLE registered_client RENAME TO oauth2_registered_client;

ALTER TABLE oauth2_registered_client
    RENAME CONSTRAINT uk_registered_client_client_id
    TO uk_oauth2_registered_client_client_id;

ALTER TABLE oauth2_authorization
    RENAME CONSTRAINT fk_oauth2_authorization_registered_client
    TO fk_oauth2_authorization_oauth2_registered_client;

ALTER TABLE oauth2_authorization_consent
    RENAME CONSTRAINT fk_oauth2_authorization_consent_registered_client
    TO fk_oauth2_authorization_consent_oauth2_registered_client;
