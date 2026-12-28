
package com.drivio.iam.security;

import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Cpf;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.iam.domain.valueobject.FullName;
import com.drivio.iam.domain.valueobject.HashedPassword;
import com.drivio.iam.infrastructure.security.DrivioUserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.security.jackson.SecurityJacksonModules;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import static org.assertj.core.api.Assertions.assertThat;

class DrivioUserPrincipalSerializationTest {

    @Test
    void shouldPreserveUserIdentityAndRoleAfterSerialization() throws Exception {
        User user = User.createDriver(
                new FullName("Driver Test"),
                new Email("driver@example.com"),
                new Cpf("41134746059"),
                new HashedPassword("hashed-password")
        );

        DrivioUserPrincipal original = DrivioUserPrincipal.from(user);

        JsonMapper mapper = createMapper();

        String serialized = mapper.writeValueAsString(original);

        DrivioUserPrincipal restored =
                mapper.readValue(serialized, DrivioUserPrincipal.class);

        assertThat(restored.userId())
                .isEqualTo(original.userId());

        assertThat(restored.getUsername())
                .isEqualTo(original.getUsername());

        assertThat(restored.isEnabled())
                .isEqualTo(original.isEnabled());

        assertThat(restored.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_DRIVER");
    }

    @Test
    void shouldNeverSerializePasswordHash() throws Exception {
        User user = User.createDriver(
                new FullName("Driver Test"),
                new Email("driver@example.com"),
                new Cpf("41134746059"),
                new HashedPassword("hashed-password")
        );

        DrivioUserPrincipal principal = DrivioUserPrincipal.from(user);

        String serialized = createMapper()
                .writeValueAsString(principal);

        assertThat(serialized)
                .doesNotContain("hashed-password")
                .doesNotContain("\"password\"");
    }

    @Test
    void shouldRestorePrincipalWithoutPassword() throws Exception {
        User user = User.createDriver(
                new FullName("Driver Test"),
                new Email("driver@example.com"),
                new Cpf("41134746059"),
                new HashedPassword("hashed-password")
        );

        JsonMapper mapper = createMapper();

        String serialized = mapper.writeValueAsString(
                DrivioUserPrincipal.from(user)
        );

        DrivioUserPrincipal restored =
                mapper.readValue(serialized, DrivioUserPrincipal.class);

        assertThat(restored.getPassword()).isNull();
    }

    private JsonMapper createMapper() {
        return JsonMapper.builder()
                .addModules(SecurityJacksonModules.getModules(
                        getClass().getClassLoader(),
                        BasicPolymorphicTypeValidator.builder()
                                .allowIfSubType(DrivioUserPrincipal.class)
                                .allowIfSubType("java.util.ImmutableCollections$")
                ))
                .build();
    }
}
