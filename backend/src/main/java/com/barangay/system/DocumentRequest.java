package com.barangay.system;

import java.time.LocalDate;

public record DocumentRequest(
        Long requestID,
        String documentType,
        String purpose,
        String purposeOther,
        String nameFirst,
        String nameMiddle,
        String nameLast,
        String address,
        int age,
        String sex,
        LocalDate birthDate) {
}