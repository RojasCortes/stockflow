package com.stockflow.users;

import com.stockflow.auth.AuthenticatedUser;
import com.stockflow.demo.DemoSettings;
import com.stockflow.shared.web.ForbiddenException;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;
    private final DemoSettings demo;

    public UserController(UserService userService, DemoSettings demo) {
        this.userService = userService;
        this.demo = demo;
    }

    @GetMapping
    public List<UserResponse> list() {
        return userService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        rejectInDemo();
        return userService.create(request);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable long id, @Valid @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        rejectInDemo();
        return userService.update(id, request, user.id());
    }

    /** Every visitor shares the demo account; one could otherwise lock out the rest. */
    private void rejectInDemo() {
        if (demo.enabled()) {
            throw new ForbiddenException("demo.read-only-users");
        }
    }
}
