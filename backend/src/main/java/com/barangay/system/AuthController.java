package com.barangay.system;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record ContactRequest(
        String email,
        String email_confirm,
        String phone
    ) {}

    public record IdentityRequest(
        String barangay_id,
        String first_name,
        String middle_name,
        String last_name,
        boolean agree_terms,
        boolean agree_privacy
    ) {}

    public record PasswordRequest(
        String password,
        String password_confirm
    ) {}

    public record LoginRequest(
        String login,
        String password
    ) {}

    @PostMapping(
        value = "/signup/contact",
        consumes = "application/json"
    )
    public Map<String, Object> signupContact(
        @RequestBody ContactRequest request,
        HttpSession session
    ) {
        session.removeAttribute("signupContact");
        session.removeAttribute("signupIdentity");

        AuthService.Contact contact =
            authService.validateContact(
                request.email(),
                request.email_confirm(),
                request.phone()
            );

        session.setAttribute("signupContact", contact);

        return Map.of("success", true);
    }

    @PostMapping(
        value = "/signup/identity",
        consumes = "application/json"
    )
    public Map<String, Object> signupIdentity(
        @RequestBody IdentityRequest request,
        HttpSession session
    ) {
        session.removeAttribute("signupIdentity");

        if (session.getAttribute("signupContact") == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "signup.errors.incomplete"
            );
        }

        if (!request.agree_terms() ||
            !request.agree_privacy()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "signup.errors.consentRequired"
            );
        }

        AuthService.Identity identity =
            authService.verifyIdentity(
                request.barangay_id(),
                request.first_name(),
                request.middle_name(),
                request.last_name()
            );

        session.setAttribute("signupIdentity", identity);

        return Map.of("success", true);
    }

    @PostMapping(
        value = "/signup/complete",
        consumes = "application/json"
    )
    public Map<String, Object> signupComplete(
        @RequestBody PasswordRequest request,
        HttpSession session
    ) {
        AuthService.Contact contact =
            (AuthService.Contact)
                session.getAttribute("signupContact");

        AuthService.Identity identity =
            (AuthService.Identity)
                session.getAttribute("signupIdentity");

        long userID = authService.register(
            contact,
            identity,
            request.password(),
            request.password_confirm()
        );

        session.removeAttribute("signupContact");
        session.removeAttribute("signupIdentity");

        return Map.of(
            "success", true,
            "userID", userID
        );
    }

    @PostMapping(
        value = "/login",
        consumes = "application/json"
    )
    public AuthService.Profile login(
        @RequestBody LoginRequest body,
        HttpServletRequest request
    ) {
        AuthService.Profile profile =
            authService.login(
                body.login(),
                body.password()
            );

        HttpSession oldSession = request.getSession(false);

        if (oldSession != null) {
            oldSession.invalidate();
        }

        HttpSession session = request.getSession(true);

        session.setAttribute("profile", profile);

        return profile;
    }

    @GetMapping("/me")
    public AuthService.Profile me(
        HttpServletRequest request
    ) {
        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("profile") == null) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "login.errors.unauthorized"
            );
        }

        return (AuthService.Profile)
            session.getAttribute("profile");
    }

    @PostMapping(
        value = "/logout",
        consumes = "application/json"
    )
    public Map<String, Object> logout(
        HttpServletRequest request
    ) {
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return Map.of("success", true);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleError(
        ResponseStatusException exception
    ) {
        return ResponseEntity
            .status(exception.getStatusCode())
            .body(Map.of(
                "error",
                exception.getReason() == null
                    ? "common.errors.generic"
                    : exception.getReason()
            ));
    }
}