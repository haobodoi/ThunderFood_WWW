package vn.edu.iuh.fit.thunderfood.util;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Quy tắc mật khẩu dùng chung cho đăng ký và đổi mật khẩu (F04).
 * BCrypt chỉ nhận tối đa 72 byte: mật khẩu Unicode (chữ có dấu chiếm 2–3 byte) có thể đủ 64 ký tự nhưng vượt 72 byte.
 */
public final class PasswordRules {
    public static final int MIN_LENGTH = 6;
    public static final int MAX_LENGTH = 64;
    public static final int MAX_BYTES = 72;
    public static final String LENGTH_MESSAGE = "Mật khẩu phải từ 6 đến 64 ký tự";
    public static final String MAX_BYTES_MESSAGE =
            "Mật khẩu quá dài: tối đa 72 byte (mỗi chữ có dấu chiếm 2–3 byte), vui lòng rút ngắn";

    private static final int REGISTRATION_MIN_LENGTH = 8;
    private static final Pattern UPPERCASE = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE = Pattern.compile("[a-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");
    private static final Pattern SPECIAL = Pattern.compile("[\\p{P}\\p{S}]");

    private PasswordRules() {}

    public static String registrationError(String password) {
        if (password == null || password.isEmpty()) return "Vui lòng nhập mật khẩu";
        if (password.codePointCount(0, password.length()) < REGISTRATION_MIN_LENGTH) {
            return "Mật khẩu phải có ít nhất 8 ký tự";
        }
        if (!UPPERCASE.matcher(password).find()) return "Mật khẩu phải có ít nhất 1 chữ in hoa (A–Z)";
        if (!LOWERCASE.matcher(password).find()) return "Mật khẩu phải có ít nhất 1 chữ in thường (a–z)";
        if (!DIGIT.matcher(password).find()) return "Mật khẩu phải có ít nhất 1 chữ số (0–9)";
        if (!SPECIAL.matcher(password).find()) return "Mật khẩu phải có ít nhất 1 ký tự đặc biệt (ví dụ @, #, !)";
        if (password.length() > MAX_LENGTH) return "Mật khẩu tối đa 64 ký tự";
        return exceedsMaxBytes(password) ? MAX_BYTES_MESSAGE : null;
    }

    public static boolean exceedsMaxBytes(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
