import { useState } from 'react';
import Icon from './Icon.jsx';

export default function TextField({
  label,
  name,
  value,
  onChange,
  onBlur,
  error,
  hint,
  type = 'text',
  placeholder,
  autoComplete,
  autoFocus = false,
  disabled = false,
  required = false,
  valid = false,
}) {
  const [visible, setVisible] = useState(false);
  const isPassword = type === 'password';
  const inputType = isPassword && visible ? 'text' : type;
  const showHint = hint && (!error || typeof hint !== 'string');
  const describedBy = [error && `${name}-error`, showHint && `${name}-hint`].filter(Boolean).join(' ') || undefined;

  return (
    <div className={`field ${error ? 'field--error' : valid ? 'field--valid' : ''}`}>
      <label className="field__label" htmlFor={name}>
        {label}
      </label>
      <div className="field__control">
        <input
          id={name}
          name={name}
          type={inputType}
          value={value}
          onChange={onChange}
          onBlur={onBlur}
          placeholder={placeholder}
          autoComplete={autoComplete}
          autoFocus={autoFocus}
          disabled={disabled}
          required={required}
          aria-invalid={Boolean(error)}
          aria-describedby={describedBy}
          className="field__input"
        />
        {isPassword && (
          <button
            type="button"
            className="field__toggle"
            onClick={() => setVisible((v) => !v)}
            aria-label={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
            tabIndex={-1}
          >
            <Icon name={visible ? 'eyeOff' : 'eye'} size={18} />
          </button>
        )}
      </div>
      {error && (
        <p className="field__error" id={`${name}-error`}>
          {error}
        </p>
      )}
      {showHint && (
        <div className="field__hint" id={`${name}-hint`}>
          {hint}
        </div>
      )}
    </div>
  );
}
