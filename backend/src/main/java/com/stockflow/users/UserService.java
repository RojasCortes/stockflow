package com.stockflow.users;

import com.stockflow.shared.web.ConflictException;
import com.stockflow.shared.web.NotFoundException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return users.findAll(Sort.by("name", "id")).stream().map(UserResponse::from).toList();
    }

    @Transactional
    public UserResponse create(@Valid CreateUserRequest request) {
        String email = request.email().toLowerCase(Locale.ROOT);
        if (users.findByEmail(email).isPresent()) {
            throw new ConflictException("email", "user.duplicate-email");
        }
        User user = new User(request.name().strip(), email,
                passwordEncoder.encode(request.password()), request.role());
        return UserResponse.from(users.save(user));
    }

    /** @param ownId user making the change, who must stay an active administrator so one always remains */
    @Transactional
    public UserResponse update(long id, @Valid UpdateUserRequest request, long ownId) {
        User user = users.findById(id).orElseThrow(() -> new NotFoundException("user.not-found"));
        if (id == ownId && (request.role() != Role.ADMIN || !request.active())) {
            throw new ConflictException(request.active() ? "role" : "active", "user.own-access");
        }
        user.update(request.name().strip(), request.role(), request.active());
        if (request.password() != null) {
            user.changePassword(passwordEncoder.encode(request.password()));
        }
        return UserResponse.from(user);
    }
}
