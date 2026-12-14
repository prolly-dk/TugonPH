package com.barangay.system;

public record Report(
        Long requestID,
        String reportTitle,
        String reportTitleOther,
        String description,
        String location) {
}