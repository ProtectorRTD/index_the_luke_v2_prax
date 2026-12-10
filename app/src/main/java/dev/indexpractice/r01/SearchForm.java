package dev.indexpractice.r01;

import java.util.Locale;

/** What the support agent typed. Empty fields are null; names are lower-cased like the stored ones. */
public record SearchForm(String email, String phone, String lastName, String firstName, String country) {

    public static SearchForm of(String email, String phone, String lastName, String firstName, String country) {
        return new SearchForm(clean(email), clean(phone), lower(lastName), lower(firstName), upper(country));
    }

    public boolean isEmpty() {
        return email == null && phone == null && lastName == null && firstName == null && country == null;
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String lower(String s) {
        String c = clean(s);
        return c == null ? null : c.toLowerCase(Locale.ROOT);
    }

    private static String upper(String s) {
        String c = clean(s);
        return c == null ? null : c.toUpperCase(Locale.ROOT);
    }
}
