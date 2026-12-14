package com.barangay.system;

import org.springframework.stereotype.Service;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final ResidentRepository residentRepository;

    private final BCryptPasswordEncoder passwordEncoder =
        new BCryptPasswordEncoder();

    public AuthService(
        UserRepository userRepository,
        ResidentRepository residentRepository
    ) {
        this.userRepository = userRepository;
        this.residentRepository = residentRepository;
    }

    // Data used during registration
    public record Contact(String email, String phone) {}

    public record Identity(
        String brngyID,
        String firstName,
        String middleName,
        String lastName
    ) {}

    // Safe account information for the frontend
    public record Profile(
        Long userID,
        String authority,
        String brngyID,
        String name,
        String nameFirst,
        String nameMiddle,
        String nameLast,
        String address,
        String picture
    ) {}

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeEmail(String email) {
        return clean(email).toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {

        String number = clean(phone)
            .replaceAll("[\\s-]", "");

        if (number.startsWith("+63")) {
            number = "0" + number.substring(3);
        }

        return number;
    }

    private ResponseStatusException badRequest(String error) {
        return new ResponseStatusException(
            HttpStatus.BAD_REQUEST, error
        );
    }

    // Registration step 1
    // Registration step 1
    public Contact validateContact(
        String email,
        String phone
    ) {
        email = normalizeEmail(email);
        phone = normalizePhone(phone);

        if (email.length() > 254 ||
            !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw badRequest("signup.errors.invalidEmail");
        }

        if (!phone.matches("09\\d{9}")) {
            throw badRequest("signup.errors.invalidPhone");
        }

        if (userRepository.existsByEmailAddress(email)) {
            throw badRequest("signup.errors.emailTaken");
        }

        if (userRepository.existsByPhoneNumber(phone)) {
            throw badRequest("signup.errors.phoneTaken");
        }

        return new Contact(email, phone);
    }

    // Registration step 2
    public Identity verifyIdentity(
        String brngyID,
        String firstName,
        String middleName,
        String lastName
    ) {
        brngyID = clean(brngyID).toUpperCase(Locale.ROOT);

        Resident resident = residentRepository
            .findByBarangayId(brngyID)
            .orElseThrow(() ->
                badRequest("signup.errors.idNotFound")
            );

        if (clean(firstName).isEmpty() ||
            clean(lastName).isEmpty() ||
            !clean(resident.getNameFirst())
                .equalsIgnoreCase(clean(firstName)) ||
            !clean(resident.getNameMiddle())
                .equalsIgnoreCase(clean(middleName)) ||
            !clean(resident.getNameLast())
                .equalsIgnoreCase(clean(lastName))) {

            throw badRequest("signup.errors.nameMismatch");
        }

        if (userRepository.existsByBarangayId(brngyID)) {
            throw badRequest("signup.errors.idTaken");
        }

        return new Identity(
            resident.getBrngyID(),
            clean(firstName),
            clean(middleName),
            clean(lastName)
        );
    }

    // Registration step 3
    @Transactional
    public long register(
        Contact contact,
        Identity identity,
        String password,
        String passwordConfirm
    ) {
        if (contact == null || identity == null) {
            throw badRequest("signup.errors.incomplete");
        }

        if (password == null || password.length() < 8 ||
            password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw badRequest("signup.errors.invalidPassword");
        }

        if (!password.equals(passwordConfirm)) {
            throw badRequest("signup.errors.passwordMismatch");
        }

        // Recheck account details before insertion
        validateContact(
            contact.email(), contact.phone()
        );

        verifyIdentity(
            identity.brngyID(),
            identity.firstName(),
            identity.middleName(),
            identity.lastName()
        );

        Resident resident = residentRepository
            .findByBarangayId(identity.brngyID())
            .orElseThrow(() ->
                badRequest("signup.errors.idNotFound")
            );

        if (clean(resident.getAddress()).isEmpty()) {
            throw badRequest("signup.errors.incompleteResident");
        }

        User user = new User();

        user.setAuthority("user");
        user.setBrngyID(resident.getBrngyID());
        user.setEmailAddress(contact.email());
        user.setPhoneNumber(contact.phone());
        user.setPassword(passwordEncoder.encode(password));

        user.setNameFirst(resident.getNameFirst());
        user.setNameMiddle(clean(resident.getNameMiddle()));
        user.setNameLast(resident.getNameLast());
        user.setAddress(resident.getAddress());

        try {
            return userRepository.save(user);
        } catch (DuplicateKeyException e) {
            throw badRequest("signup.errors.accountTaken");
        }
    }

    // Login
    public Profile login(String login, String password) {

        String identifier = clean(login);

        User user;

        if (identifier.contains("@")) {

            user = userRepository
                .findByEmailAddress(normalizeEmail(identifier))
                .orElse(null);

        } else {

            user = userRepository
                .findByPhoneNumber(normalizePhone(identifier))
                .orElse(null);
        }

        if (user == null || password == null ||
            password.getBytes(StandardCharsets.UTF_8).length > 72 ||
            user.getPassword() == null ||
            !passwordEncoder.matches(password, user.getPassword())) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "login.errors.invalid"
            );
        }

        String fullName = (
            clean(user.getNameFirst()) + " " +
            clean(user.getNameMiddle()) + " " +
            clean(user.getNameLast())
        ).trim().replaceAll("\\s+", " ");

        if ("disabled".equals(user.getAuthority())) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "login.errors.invalid"
        );
}

       return new Profile(
            user.getUserID(),
            user.getAuthority(),
            user.getBrngyID(),
            fullName,
            user.getNameFirst(),
            clean(user.getNameMiddle()),
            user.getNameLast(),
            user.getAddress(),
            null
        );
    }
}