package vn.edu.iuh.fit.thunderfood.util;

import java.nio.charset.StandardCharsets;

/**
 * Quy tắc mật khẩu dùng chung cho đăng ký và đổi mật khẩu (F04).
 * BCrypt chỉ nhận tối đa 72 byte: mật khẩu Unicode (chữ có dấu chiếm 2–3 byte) có thể đủ 64 ký tự nhưng vượt 72 byte.
 */
public final class PasswordRules {
    public static final int MIN_LENGTH = 6;
    public static final int MAX_LENGTH = 64;
    public static final int MAX_BYTES = 72;
    public static final String LENGTH_MESSAGE = "Mật khẩu phải từ 6 đến 64 ký tự";
    public static final String MAX_BYTES_MESSAGE = "Mật khẩu quá dài: tối đa 72 byte (mỗi chữ có dấu chiếm 2–3 byte), vui lòng rút ngắn";

    private PasswordRules() {
    }

    public static boolean exceedsMaxBytes(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
    }
}
