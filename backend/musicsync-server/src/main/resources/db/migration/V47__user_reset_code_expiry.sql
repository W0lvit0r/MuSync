-- Password reset codes now expire. reset_code holds a BCrypt hash of the code
-- (60 chars, fits the existing varchar(255)). Codes issued before this
-- migration were stored in plain text and have no expiry: clear them, so they
-- can't be used any more. Affected users simply request a new code.
ALTER TABLE users ADD COLUMN reset_code_expires_at timestamp(6) with time zone;
UPDATE users SET reset_code = NULL;
