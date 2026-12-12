package com.setu.service;

import com.setu.domain.Voter;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Groups the voters of one part into families using what the roll prints:
 * <ul>
 *   <li>the "Father's / Mother's / Husband's Name" of a voter matched to another voter's name,</li>
 *   <li>children of the same parent (siblings),</li>
 *   <li>the same house number with the same surname.</li>
 * </ul>
 * It sets {@code relativeVoterId} when the parent or husband is found, and a shared {@code familyId}.
 */
@Component
public class FamilyLinker {

    public static String cleanHouse(String h) {
        if (h == null) return "";
        String s = h.trim().toUpperCase();
        if (s.matches("[-.?0]*|NO|NA|N/A|NIL") || s.contains("AGE") || s.contains("GENDER") || s.contains(":") || s.length() > 12) return "";
        return s.replaceAll("\\s+", "");
    }

    static List<String> tokens(String name) {
        if (name == null) return List.of();
        String s = name.toUpperCase().replaceAll("[^A-Z ]", " ").trim();
        if (s.isEmpty()) return List.of();
        return List.of(s.split("\\s+"));
    }

    public void link(List<Voter> list) {
        Map<Long, Long> parent = new HashMap<>();
        for (Voter v : list) parent.put(v.getId(), v.getId());

        // index by first + last name token
        Map<String, List<Voter>> byFirstLast = new HashMap<>();
        for (Voter v : list) {
            List<String> t = tokens(v.getName());
            if (t.size() >= 2) byFirstLast.computeIfAbsent(t.get(0) + "|" + t.get(t.size() - 1), k -> new ArrayList<>()).add(v);
        }

        for (Voter a : list) {
            a.setRelativeVoterId(null);
            List<String> rt = tokens(a.getRelativeName());
            if (rt.size() < 2) continue;
            List<Voter> cands = new ArrayList<>(byFirstLast.getOrDefault(rt.get(0) + "|" + rt.get(rt.size() - 1), List.of()));
            cands.removeIf(b -> b.getId().equals(a.getId()));
            String rel = a.getRelationType() == null ? "" : a.getRelationType();
            String wantGender = switch (rel) {
                case "Father", "Husband" -> "Male";
                case "Mother", "Wife" -> "Female";
                default -> null;
            };
            if (wantGender != null) cands.removeIf(b -> b.getGender() != null && !wantGender.equalsIgnoreCase(b.getGender()));
            if (rel.equals("Father") || rel.equals("Mother"))
                cands.removeIf(b -> a.getAge() != null && b.getAge() != null && b.getAge() < a.getAge() + 14);
            if (cands.size() > 1) {
                // prefer the one living in the same house
                String h = cleanHouse(a.getHouseNo());
                List<Voter> same = cands.stream().filter(b -> !h.isEmpty() && h.equals(cleanHouse(b.getHouseNo()))).toList();
                if (same.size() == 1) cands = new ArrayList<>(same);
            }
            if (cands.size() == 1) {
                a.setRelativeVoterId(cands.get(0).getId());
                union(parent, a.getId(), cands.get(0).getId());
            }
        }

        // same printed relative: children (Father: X) and wife (Husband: X) of the same man,
        // or children of the same mother, belong to one family even when X is not a voter here
        Map<String, List<Voter>> byParent = new HashMap<>();
        for (Voter v : list) {
            String key = relativeKey(v);
            if (key != null) byParent.computeIfAbsent(key, k -> new ArrayList<>()).add(v);
        }
        for (List<Voter> g : byParent.values()) for (int i = 1; i < g.size(); i++) union(parent, g.get(0).getId(), g.get(i).getId());

        // same house + same surname
        Map<String, List<Voter>> byHouse = new HashMap<>();
        for (Voter v : list) {
            String h = cleanHouse(v.getHouseNo());
            if (h.isEmpty() || v.getSurname() == null) continue;
            byHouse.computeIfAbsent(h + "|" + v.getSurname(), k -> new ArrayList<>()).add(v);
        }
        for (List<Voter> g : byHouse.values()) for (int i = 1; i < g.size(); i++) union(parent, g.get(0).getId(), g.get(i).getId());

        // assign readable ids, numbered by first serial in each group
        Map<Long, List<Voter>> groups = new TreeMap<>();
        for (Voter v : list) groups.computeIfAbsent(find(parent, v.getId()), k -> new ArrayList<>()).add(v);
        List<List<Voter>> ordered = new ArrayList<>(groups.values());
        ordered.sort(Comparator.comparing(g -> g.stream().mapToInt(x -> x.getSerialNo() == null ? 0 : x.getSerialNo()).min().orElse(0)));
        int n = 1;
        for (List<Voter> g : ordered) {
            Integer part = g.get(0).getPartNo();
            String id = "P" + (part == null ? 0 : part) + "-F" + String.format("%04d", n++);
            for (Voter v : g) v.setFamilyId(id);
        }
    }

    /** "M|FIRST LAST" for a man named as father or husband, "F|FIRST LAST" for a mother; null otherwise. */
    public static String relativeKey(Voter v) {
        String rel = v.getRelationType();
        String sex;
        if ("Father".equals(rel) || "Husband".equals(rel)) sex = "M";
        else if ("Mother".equals(rel)) sex = "F";
        else return null;
        List<String> rt = tokens(v.getRelativeName());
        if (rt.size() < 2) return null;
        return sex + "|" + rt.get(0) + " " + rt.get(rt.size() - 1);
    }

    private static Long find(Map<Long, Long> p, Long x) {
        while (!p.get(x).equals(x)) {
            p.put(x, p.get(p.get(x)));
            x = p.get(x);
        }
        return x;
    }

    private static void union(Map<Long, Long> p, Long a, Long b) {
        Long ra = find(p, a), rb = find(p, b);
        if (!ra.equals(rb)) p.put(ra, rb);
    }
}
