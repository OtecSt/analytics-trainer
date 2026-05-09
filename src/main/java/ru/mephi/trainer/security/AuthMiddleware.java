package ru.mephi.trainer.security;

import io.javalin.http.Context;
import io.javalin.http.Handler;
import ru.mephi.trainer.domain.Role;
import ru.mephi.trainer.exception.ApiException;

import java.util.Set;

public class AuthMiddleware {

    public static final String CTX_PRINCIPAL = "principal";

    private final JwtService jwt;

    public AuthMiddleware(JwtService jwt) { this.jwt = jwt; }

    public Handler optional() {
        return ctx -> {
            String header = ctx.header("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring("Bearer ".length()).trim();
                try {
                    JwtService.Principal p = jwt.verify(token);
                    ctx.attribute(CTX_PRINCIPAL, p);
                } catch (Exception ignored) {}
            }
        };
    }

    public static JwtService.Principal principal(Context ctx) {
        JwtService.Principal p = ctx.attribute(CTX_PRINCIPAL);
        if (p == null) throw new ApiException(401, "authentication required");
        return p;
    }

    public static JwtService.Principal requireRole(Context ctx, Role... allowed) {
        JwtService.Principal p = principal(ctx);
        Set<Role> allowedSet = Set.of(allowed);
        if (!allowedSet.contains(p.role())) {
            throw new ApiException(403, "forbidden: role " + p.role() + " not allowed");
        }
        return p;
    }
}
