ALTER TABLE verification_token ADD COLUMN purpose varchar(20) NOT NULL DEFAULT 'EMAIL_VERIFICATION';
ALTER TABLE verification_token ADD CONSTRAINT verification_token_purpose CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'));
