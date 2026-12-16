package com.mchsofts.cultivo;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Attribution metadata and integrity verification for mchsofts.
 * This project is open-source, but removing or altering the mchsofts rights is prohibited.
 */
final class AppCredits {
    static final String BRAND = "mchsofts";
    static final String SITE = "mchsofts.com";
    static final String URL = "https://mchsofts.com";
    static final String RIGHTS_LINE = "© " + BRAND + " — " + SITE + "  •  جميع الحقوق محفوظة";
    static final String OPEN_SOURCE_NOTICE =
        "هذه اللعبة مفتوحة المصدر ومتاحة للتعلّم والتطوير، لكن يُمنع منعًا باتًا حذف أو استبدال حقوق المبرمج ("
        + BRAND + ") أو نسب العمل لغير صاحبه.";

    // SHA-256 of canonical "brand|site|url" attribution
    private static final String EXPECTED_SHA256 =
        "ac7e999de1d209a597af72b55e56f9e2bf7a253ee545160c11754c95cd5d33a2";

    private static volatile int cachedState = 0; // 0 = unchecked, 1 = ok, -1 = invalid

    static boolean isIntact(String brand, String site, String url, String rightsLine, String notice) {
        if (brand == null || site == null || url == null || rightsLine == null || notice == null) return false;
        String b = brand.trim().toLowerCase(java.util.Locale.ROOT);
        String s = site.trim().toLowerCase(java.util.Locale.ROOT);
        String u = url.trim().toLowerCase(java.util.Locale.ROOT);
        if (b.isEmpty() || s.isEmpty() || u.isEmpty()) return false;
        if (!rightsLine.toLowerCase(java.util.Locale.ROOT).contains(b)) return false;
        if (!rightsLine.toLowerCase(java.util.Locale.ROOT).contains(s)) return false;
        if (!notice.toLowerCase(java.util.Locale.ROOT).contains(b)) return false;
        return EXPECTED_SHA256.equals(sha256(b + "|" + s + "|" + u));
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean intact() {
        int s = cachedState;
        if (s != 0) return s == 1;
        boolean ok = isIntact(BRAND, SITE, URL, RIGHTS_LINE, OPEN_SOURCE_NOTICE);
        cachedState = ok ? 1 : -1;
        return ok;
    }

    static void requireIntact() {
        if (!intact()) {
            throw new IllegalStateException("Attribution rights verification failed.");
        }
    }
}
