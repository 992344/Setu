package com.setu.service;

/**
 * Filters shared by the voter list API and the chatbot tools. Every field is optional.
 */
public record VoterFilter(
        String q,
        String color,
        Boolean voted,
        Boolean hasMobile,
        String workStatus,
        String surname,
        String houseNo,
        String section,
        String gender,
        Integer minAge,
        Integer maxAge,
        Integer partNo,
        Boolean important,
        Boolean needsReview,
        String familyId
) {
    public static VoterFilter empty() {
        return new VoterFilter(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }
}
