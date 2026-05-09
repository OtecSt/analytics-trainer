package ru.mephi.trainer.it;

import org.junit.jupiter.api.Test;
import ru.mephi.trainer.domain.Role;
import ru.mephi.trainer.exception.ApiException;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceIT extends BaseIntegrationTest {

    @Test
    void register_creates_user_and_returns_token() {
        var r = authService.register("alice", "secret123");
        assertEquals("alice", r.user().username());
        assertEquals(Role.USER, r.user().role());
        assertNotNull(r.token());
    }

    @Test
    void duplicate_register_yields_409() {
        authService.register("bob", "secret123");
        assertEquals(409, assertThrows(ApiException.class,
                () -> authService.register("bob", "secret123")).statusCode());
    }

    @Test
    void wrong_password_yields_401() {
        authService.register("carol", "secret123");
        assertEquals(401, assertThrows(ApiException.class,
                () -> authService.login("carol", "WRONG")).statusCode());
    }

    @Test
    void ensureAdmin_creates_admin_role() {
        authService.ensureAdmin("admin", "admin123");
        var r = authService.login("admin", "admin123");
        assertEquals(Role.ADMIN, r.user().role());
    }

    @Test
    void register_validates_inputs() {
        assertEquals(400, assertThrows(ApiException.class,
                () -> authService.register("ab", "secret123")).statusCode());
        assertEquals(400, assertThrows(ApiException.class,
                () -> authService.register("with space", "secret123")).statusCode());
        assertEquals(400, assertThrows(ApiException.class,
                () -> authService.register("alice", "12345")).statusCode());
    }
}
