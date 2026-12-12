package com.setu.service;

import com.setu.domain.Voter;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FamilyLinkerTest {

    private static Voter v(long id, int serial, String name, String rel, String relative, String house, int age, String gender) {
        Voter x = new Voter();
        ReflectionTestUtils.setField(x, "id", id);
        x.setPartNo(187);
        x.setSerialNo(serial);
        x.setName(name);
        x.setRelationType(rel);
        x.setRelativeName(relative);
        x.setHouseNo(house);
        x.setAge(age);
        x.setGender(gender);
        x.setSurname(ImportService.surname(name));
        return x;
    }

    @Test
    void linksParentsSpousesAndSiblings() {
        Voter father = v(1, 1, "Balwant Rama Jadhav", "Father", "Rama Jadhav", "863", 78, "Male");
        Voter mother = v(2, 2, "Anjana Balwant Jadhav", "Husband", "Balwant Jadhav", "863", 76, "Female");
        Voter son = v(3, 3, "Sanjay Balwant Jadhav", "Father", "Balwant Jadhav", "863", 53, "Male");
        Voter son2 = v(4, 4, "Jaykar Balwant Jadhav", "Father", "Balwant Jadhav", "", 50, "Male");
        Voter other = v(5, 5, "Deepak Kisan Gayakwad", "Father", "Kisan Gayakwad", "856A", 58, "Male");
        List<Voter> list = new ArrayList<>(List.of(father, mother, son, son2, other));

        new FamilyLinker().link(list);

        assertEquals(1L, son.getRelativeVoterId());
        assertEquals(1L, mother.getRelativeVoterId());
        assertEquals(son.getFamilyId(), father.getFamilyId());
        assertEquals(son.getFamilyId(), son2.getFamilyId());
        assertEquals(son.getFamilyId(), mother.getFamilyId());
        assertNotEquals(son.getFamilyId(), other.getFamilyId());

        assertEquals("FATHER", VoterService.label(son, father));
        assertEquals("MOTHER", VoterService.label(son, mother));
        assertEquals("BROTHER", VoterService.label(son, son2));
        assertEquals("SON", VoterService.label(father, son));
        assertEquals("WIFE", VoterService.label(father, mother));
    }

    @Test
    void cleansJunkHouseNumbers() {
        assertEquals("", FamilyLinker.cleanHouse("-"));
        assertEquals("", FamilyLinker.cleanHouse("NO"));
        assertEquals("", FamilyLinker.cleanHouse("01AAE:22GENDER:MALE"));
        assertEquals("861K", FamilyLinker.cleanHouse(" 861 k"));
    }

    @Test
    void fixesMisreadSerials() {
        List<OcrService.Row> rows = new ArrayList<>();
        for (Integer s : new Integer[]{1, 2, null, 4, 77, 6}) rows.add(new OcrService.Row(s, "E" + s, "N", null, null, "", 30, "Male", null, 3, false));
        OcrService.fixSerials(rows);
        assertEquals(List.of(1, 2, 3, 4, 5, 6), rows.stream().map(OcrService.Row::serial).toList());
    }
}
