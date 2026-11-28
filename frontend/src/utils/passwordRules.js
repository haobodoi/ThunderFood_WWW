// Quy tắc mật khẩu khớp với backend (util/PasswordRules.java): 6–64 ký tự và tối đa 72 byte UTF-8 vì giới hạn của BCrypt.
export const PASSWORD_MIN_LENGTH = 6;
export const PASSWORD_MAX_LENGTH = 64;
export const PASSWORD_MAX_BYTES = 72;
export const PASSWORD_MAX_BYTES_MESSAGE = 'Mật khẩu quá dài: tối đa 72 byte (mỗi chữ có dấu chiếm 2–3 byte), vui lòng rút ngắn';

const encoder = new TextEncoder();

export const passwordByteLength = value => encoder.encode(value ?? '').length;

/** Trả về thông báo lỗi, hoặc chuỗi rỗng khi mật khẩu hợp lệ. */
export function validatePassword(value, label = 'Mật khẩu') {
  if (!value) return `Vui lòng nhập ${label.toLowerCase()}`;
  if (value.length < PASSWORD_MIN_LENGTH || value.length > PASSWORD_MAX_LENGTH) {
    return `${label} phải từ ${PASSWORD_MIN_LENGTH} đến ${PASSWORD_MAX_LENGTH} ký tự`;
  }
  if (passwordByteLength(value) > PASSWORD_MAX_BYTES) return PASSWORD_MAX_BYTES_MESSAGE;
  return '';
}
