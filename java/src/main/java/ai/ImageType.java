// ImageType: what kind of picture a file really is, read from its first bytes ("magic numbers").
// The browser's own Content-Type can be wrong or faked, so the quiz checks the bytes instead.
package ai;

import java.nio.charset.StandardCharsets;

public final class ImageType {

    private ImageType() {}

    /** "image/jpeg", "image/png", "image/webp", "image/heic" or "image/heif"; null if it is none of them. */
    public static String detect(byte[] b) {
        if (b == null || b.length < 12) return null;
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (ascii(b, 0, 4).equals("RIFF") && ascii(b, 8, 4).equals("WEBP")) return "image/webp";
        if (ascii(b, 4, 4).equals("ftyp")) { // iPhone photos
            String brand = ascii(b, 8, 4);
            if (brand.equals("heic") || brand.equals("heix") || brand.equals("hevc")) return "image/heic";
            if (brand.equals("mif1") || brand.equals("msf1") || brand.equals("heif")) return "image/heif";
        }
        return null;
    }

    private static String ascii(byte[] b, int from, int length) {
        return new String(b, from, length, StandardCharsets.US_ASCII);
    }
}
