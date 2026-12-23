package com.drivio.iam.application.port.out;

import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Cpf;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.iam.domain.valueobject.UserId;

import java.util.Optional;

public interface UserRepository {

    boolean existsByEmail(Email email);

    boolean existsByCpf(Cpf cpf);

    Optional<User> findByEmail(Email email);

    Optional<User> findById(UserId userId);

    User save(User user);
}
