package ru.sibadi.career;

import java.util.*;

// Соответствие вакансии резюме: взвешенная сумма 4 совпадений (веса в сумме = 1)
class Match {
    static final double SPECIALTY = 0.4, SKILLS = 0.3, TYPE = 0.15, PLACE = 0.15;

    static int percent(String faculty, String mySkills, String myType, String myCity,
                       String direction, String needSkills, String type, String city) {
        var have = split(mySkills);
        var need = split(needSkills);
        double skills = need.isEmpty() ? 0 : (double) need.stream().filter(have::contains).count() / need.size();
        double score = SPECIALTY * same(faculty, direction) + SKILLS * skills + TYPE * same(myType, type)
            + PLACE * (norm(city).startsWith("удал") ? 1 : same(myCity, city));
        return (int) Math.round(score * 100);
    }

    private static String norm(String s) { return s == null ? "" : s.trim().toLowerCase(); }
    private static int same(String a, String b) { return !norm(a).isEmpty() && norm(a).equals(norm(b)) ? 1 : 0; }
    private static Set<String> split(String s) {
        var r = new HashSet<String>();
        for (var x : norm(s).split("[,;]")) if (!x.isBlank()) r.add(x.trim());
        return r;
    }
}
