package com.barangay.system;

import java.time.LocalDate;

public record News(
        Long newsID,
        String headline,
        String summary,
        String body,
        String imageUrl,
        String imageAlt,
        LocalDate datePublished) {
}