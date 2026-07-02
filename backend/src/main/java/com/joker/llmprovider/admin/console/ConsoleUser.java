package com.joker.llmprovider.admin.console;

import java.util.List;

public record ConsoleUser(
    Long id,
    String username,
    String displayName,
    String email,
    boolean root,
    List<String> roles
) {
    public boolean admin() {
        return root || roles.contains("ROOT") || roles.contains("ADMIN");
    }
}
