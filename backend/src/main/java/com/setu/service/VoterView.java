package com.setu.service;

import com.setu.domain.Voter;

/** What the app and the chatbot see for one voter. */
public record VoterView(
        Long id, Integer partNo, Integer serialNo, String epic, String name, String relationType,
        String relativeName, String houseNo, Integer age, String gender, String surname, String section,
        String familyId, Long relativeVoterId, boolean needsReview,
        String color, boolean voted, boolean important, String mobile, String notes, String work,
        String workStatus, String updatedBy, String updatedAt,
        /** Only filled in family answers: how this person is related to the voter asked about. */
        String relationToSelected
) {
    public static VoterView of(Voter v) {
        return of(v, null);
    }

    public static VoterView of(Voter v, String relationToSelected) {
        return new VoterView(v.getId(), v.getPartNo(), v.getSerialNo(), v.getEpic(), v.getName(), v.getRelationType(),
                v.getRelativeName(), v.getHouseNo(), v.getAge(), v.getGender(), v.getSurname(), v.getSection(),
                v.getFamilyId(), v.getRelativeVoterId(), v.isNeedsReview(),
                v.getColor(), v.isVoted(), v.isImportant(), v.getMobile(), v.getNotes(), v.getWork(),
                v.getWorkStatus(), v.getUpdatedBy(), v.getUpdatedAt() == null ? null : v.getUpdatedAt().toString(),
                relationToSelected);
    }
}
