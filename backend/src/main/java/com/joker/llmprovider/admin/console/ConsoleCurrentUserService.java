package com.joker.llmprovider.admin.console;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

@Service
public class ConsoleCurrentUserService {
    static final String HEADER_NAME = "X-Console-User";
    private static final String DEFAULT_USERNAME = "user";

    private final ConsoleMapper mapper;

    public ConsoleCurrentUserService(ConsoleMapper mapper) {
        this.mapper = mapper;
    }

    public ConsoleUser current() {
        ConsoleMapper.UserIdentityRow identity = null;
        String requestedUsername = requestedUsername();
        if (requestedUsername != null && !requestedUsername.isBlank()) {
            identity = mapper.findEnabledUserIdentityByUsername(requestedUsername.trim());
        }
        if (identity == null) {
            identity = mapper.findEnabledUserIdentityByUsername(DEFAULT_USERNAME);
        }
        if (identity == null) {
            identity = mapper.findFirstEnabledOrdinaryUser();
        }
        if (identity == null) {
            throw new IllegalStateException("default user is not initialized");
        }

        List<String> roles = mapper.listUserRoleCodes(identity.id());
        return new ConsoleUser(
            identity.id(),
            identity.username(),
            identity.displayName(),
            identity.email(),
            identity.root(),
            roles
        );
    }

    private String requestedUsername() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            return request.getHeader(HEADER_NAME);
        }
        return null;
    }
}
