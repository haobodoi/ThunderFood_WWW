// Giới hạn dùng chung cho đổi mật khẩu và đăng ký. Đăng ký có thêm quy tắc mật khẩu mạnh.
export const PASSWORD_MIN_LENGTH = 6;
export const PASSWORD_MAX_LENGTH = 64;
export const PASSWORD_MAX_BYTES = 72;
export const PASSWORD_MAX_BYTES_MESSAGE =
  'Mật khẩu quá dài: tối đa 72 byte (mỗi chữ có dấu chiếm 2–3 byte), vui lòng rút ngắn';

const encoder = new TextEncoder();

export const passwordByteLength = (value) => encoder.encode(value ?? '').length;

/** Trả về thông báo lỗi, hoặc chuỗi rỗng khi mật khẩu hợp lệ. */
export function validatePassword(value, label = 'Mật khẩu') {
  if (!value) return `Vui lòng nhập ${label.toLowerCase()}`;
  if (value.length < PASSWORD_MIN_LENGTH || value.length > PASSWORD_MAX_LENGTH) {
    return `${label} phải từ ${PASSWORD_MIN_LENGTH} đến ${PASSWORD_MAX_LENGTH} ký tự`;
  }
  if (passwordByteLength(value) > PASSWORD_MAX_BYTES) return PASSWORD_MAX_BYTES_MESSAGE;
  return '';
}

// Các tiêu chí này dùng chung cho danh sách trực tiếp và kiểm tra khi gửi form.
export const registrationPasswordRules = [
  { id: 'length', label: 'Ít nhất 8 ký tự', test: (value) => [...value].length >= 8 },
  { id: 'uppercase', label: 'Ít nhất 1 chữ in hoa (A–Z)', test: (value) => /[A-Z]/.test(value) },
  { id: 'lowercase', label: 'Ít nhất 1 chữ in thường (a–z)', test: (value) => /[a-z]/.test(value) },
  { id: 'digit', label: 'Ít nhất 1 chữ số (0–9)', test: (value) => /[0-9]/.test(value) },
  { id: 'special', label: 'Ít nhất 1 ký tự đặc biệt (ví dụ @, #, !)', test: (value) => /[\p{P}\p{S}]/u.test(value) },
];

export function validateRegistrationPassword(value) {
  if (!value) return 'Vui lòng nhập mật khẩu';
  const unmetRule = registrationPasswordRules.find((rule) => !rule.test(value));
  if (unmetRule) return `Mật khẩu phải có ${unmetRule.label.toLowerCase()}`;
  return validatePassword(value);
}

export function validatePasswordConfirmation(password, confirmation) {
  if (!confirmation) return 'Vui lòng nhập lại mật khẩu';
  return confirmation === password ? '' : 'Mật khẩu xác nhận không khớp';
}
