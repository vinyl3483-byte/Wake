-- Telefam Authentication & Security Schema with Strict Row-Level Security (RLS)
-- All PII columns store AES-256-GCM ciphertext; lookups use HMAC-SHA256 blind indexes.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Dedicated least-privilege database roles
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'telefam_auth_service') THEN
        CREATE ROLE telefam_auth_service NOLOGIN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'telefam_app_user') THEN
        CREATE ROLE telefam_app_user NOLOGIN;
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS telefam_users (
    user_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    identifier_blind_index TEXT NOT NULL UNIQUE,
    google_sub_blind_index TEXT UNIQUE,
    channel TEXT NOT NULL CHECK (channel IN ('PHONE', 'EMAIL', 'GOOGLE')),
    encrypted_identifier BYTEA NOT NULL,
    masked_identifier TEXT NOT NULL,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_devices (
    device_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    device_fp_hash TEXT NOT NULL,
    ip_fp_hash TEXT NOT NULL,
    hardware_digest_hash TEXT NOT NULL,
    encrypted_device_metadata BYTEA NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, device_fp_hash)
);

CREATE TABLE IF NOT EXISTS telefam_otp_challenges (
    challenge_id TEXT PRIMARY KEY,
    channel TEXT NOT NULL CHECK (channel IN ('PHONE', 'EMAIL')),
    account_blind_index TEXT NOT NULL,
    device_fp_hash TEXT NOT NULL,
    ip_fp_hash TEXT NOT NULL,
    otp_hmac_hash TEXT NOT NULL,
    link_token_hash TEXT,
    encrypted_target BYTEA NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_rate_limits (
    dimension TEXT NOT NULL CHECK (dimension IN ('ACCOUNT', 'DEVICE', 'IP')),
    bucket_hash TEXT NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    cooldown_until TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (dimension, bucket_hash)
);

CREATE TABLE IF NOT EXISTS telefam_sessions (
    session_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    device_fp_hash TEXT NOT NULL,
    ip_fp_hash TEXT NOT NULL,
    token_family_id UUID NOT NULL,
    refresh_token_hash TEXT NOT NULL UNIQUE,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_audit_events (
    event_id BIGSERIAL PRIMARY KEY,
    user_id UUID,
    event_type TEXT NOT NULL,
    device_fp_hash TEXT NOT NULL,
    ip_fp_hash TEXT NOT NULL,
    encrypted_context BYTEA,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_telefam_otp_link ON telefam_otp_challenges(link_token_hash) WHERE link_token_hash IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_telefam_rate_until ON telefam_rate_limits(cooldown_until);
CREATE INDEX IF NOT EXISTS idx_telefam_sessions_user ON telefam_sessions(user_id) WHERE revoked = FALSE;

-- Enable & Force Row-Level Security on ALL tables
ALTER TABLE telefam_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_users FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_devices FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_otp_challenges ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_otp_challenges FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_rate_limits ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_rate_limits FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_sessions FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_audit_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_audit_events FORCE ROW LEVEL SECURITY;

-- Zero-trust default deny: revoke PUBLIC access
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC;

-- Authenticated user policies (strictly scoped to app.current_user_id)
CREATE POLICY users_self_select ON telefam_users
    FOR SELECT TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY users_self_update ON telefam_users
    FOR UPDATE TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY devices_self_all ON telefam_devices
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY sessions_self_select ON telefam_sessions
    FOR SELECT TO telefam_app_user
    USING (
        user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid
        AND device_fp_hash = NULLIF(current_setting('app.current_device_fp', true), '')
    );

CREATE POLICY sessions_self_revoke ON telefam_sessions
    FOR UPDATE TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (revoked = TRUE);

CREATE POLICY audit_self_select ON telefam_audit_events
    FOR SELECT TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

-- Auth pipeline service role policies (only the Ktor auth service executes OTP/rate-limit ops)
CREATE POLICY service_users_all ON telefam_users FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_devices_all ON telefam_devices FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_otp_all ON telefam_otp_challenges FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_ratelimit_all ON telefam_rate_limits FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_sessions_all ON telefam_sessions FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_audit_insert ON telefam_audit_events FOR INSERT TO telefam_auth_service WITH CHECK (TRUE);

GRANT SELECT, UPDATE ON telefam_users TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_devices TO telefam_app_user;
GRANT SELECT, UPDATE ON telefam_sessions TO telefam_app_user;
GRANT SELECT ON telefam_audit_events TO telefam_app_user;

GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_users, telefam_devices, telefam_otp_challenges, telefam_rate_limits, telefam_sessions TO telefam_auth_service;
GRANT INSERT, SELECT ON telefam_audit_events TO telefam_auth_service;

CREATE TABLE IF NOT EXISTS telefam_user_preferences (
    user_id UUID PRIMARY KEY REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    theme_mode TEXT NOT NULL DEFAULT 'SYSTEM' CHECK (theme_mode IN ('SYSTEM', 'DARK', 'LIGHT')),
    theme_preset_id TEXT NOT NULL DEFAULT 'classic_telefam',
    bubble_style_id TEXT NOT NULL DEFAULT 'crimson_classic',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE telefam_user_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_user_preferences FORCE ROW LEVEL SECURITY;

CREATE POLICY prefs_self_all ON telefam_user_preferences
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY service_prefs_all ON telefam_user_preferences
    FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);

GRANT SELECT, INSERT, UPDATE ON telefam_user_preferences TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_user_preferences TO telefam_auth_service;

CREATE TABLE IF NOT EXISTS telefam_profiles (
    user_id UUID PRIMARY KEY REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    display_name TEXT NOT NULL DEFAULT 'Telefam User',
    username TEXT NOT NULL UNIQUE,
    bio TEXT NOT NULL DEFAULT '',
    country_code CHAR(2) NOT NULL DEFAULT 'KE',
    country_trusted_by_phone BOOLEAN NOT NULL DEFAULT FALSE,
    gender TEXT NOT NULL DEFAULT 'UNSPECIFIED' CHECK (gender IN ('UNSPECIFIED', 'FEMALE', 'MALE', 'NON_BINARY', 'OTHER')),
    avatar_media_id TEXT,
    background_media_ids TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
    followers_count BIGINT NOT NULL DEFAULT 0,
    following_count BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_media_objects (
    media_id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    kind TEXT NOT NULL CHECK (kind IN ('AVATAR', 'BACKGROUND')),
    sha256_fingerprint TEXT NOT NULL,
    mime_type TEXT NOT NULL DEFAULT 'image/jpeg',
    byte_size INTEGER NOT NULL CHECK (byte_size > 0),
    storage_key TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_telefam_profiles_username ON telefam_profiles(username);
CREATE INDEX IF NOT EXISTS idx_telefam_media_user ON telefam_media_objects(user_id);

ALTER TABLE telefam_profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_profiles FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_media_objects ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_media_objects FORCE ROW LEVEL SECURITY;

CREATE POLICY profiles_self_all ON telefam_profiles
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY service_profiles_all ON telefam_profiles
    FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);

CREATE POLICY media_self_all ON telefam_media_objects
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY service_media_all ON telefam_media_objects
    FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);

GRANT SELECT, INSERT, UPDATE ON telefam_profiles TO telefam_app_user;
GRANT SELECT, INSERT, DELETE ON telefam_media_objects TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_profiles, telefam_media_objects TO telefam_auth_service;

CREATE TABLE IF NOT EXISTS telefam_follows (
    follower_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    target_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (follower_id, target_id),
    CHECK (follower_id <> target_id)
);

CREATE TABLE IF NOT EXISTS telefam_nicknames (
    owner_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    target_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    nickname TEXT NOT NULL DEFAULT '',
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (owner_id, target_id)
);

CREATE TABLE IF NOT EXISTS telefam_blocks (
    blocker_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE TABLE IF NOT EXISTS telefam_reports (
    report_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    target_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    reason TEXT NOT NULL,
    details TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_subscriptions (
    subscriber_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    creator_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (subscriber_id, creator_id),
    CHECK (subscriber_id <> creator_id)
);

CREATE TABLE IF NOT EXISTS telefam_bot_risk_scores (
    user_id UUID PRIMARY KEY REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    risk_score INTEGER NOT NULL DEFAULT 0,
    action_count_1m INTEGER NOT NULL DEFAULT 0,
    unfollow_churn_1m INTEGER NOT NULL DEFAULT 0,
    blocked_until TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_telefam_follows_target ON telefam_follows(target_id);
CREATE INDEX IF NOT EXISTS idx_telefam_blocks_blocked ON telefam_blocks(blocked_id);
CREATE INDEX IF NOT EXISTS idx_telefam_subscriptions_creator ON telefam_subscriptions(creator_id);
CREATE INDEX IF NOT EXISTS idx_telefam_reports_target ON telefam_reports(target_id);

ALTER TABLE telefam_follows ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_follows FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_nicknames ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_nicknames FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_blocks ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_blocks FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_reports ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_reports FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_subscriptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_subscriptions FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_bot_risk_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_bot_risk_scores FORCE ROW LEVEL SECURITY;

CREATE POLICY profiles_directory_select ON telefam_profiles
    FOR SELECT TO telefam_app_user
    USING (
        NULLIF(current_setting('app.current_user_id', true), '')::uuid IS NOT NULL
        AND NOT EXISTS (
            SELECT 1 FROM telefam_blocks b
            WHERE (b.blocker_id = user_id AND b.blocked_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
               OR (b.blocker_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid AND b.blocked_id = user_id)
        )
    );

CREATE POLICY media_profile_public_select ON telefam_media_objects
    FOR SELECT TO telefam_app_user
    USING (
        NULLIF(current_setting('app.current_user_id', true), '')::uuid IS NOT NULL
        AND kind IN ('AVATAR', 'BACKGROUND')
        AND NOT EXISTS (
            SELECT 1 FROM telefam_blocks b
            WHERE (b.blocker_id = user_id AND b.blocked_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
               OR (b.blocker_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid AND b.blocked_id = user_id)
        )
    );

CREATE POLICY follows_non_blocked_select ON telefam_follows
    FOR SELECT TO telefam_app_user
    USING (
        NULLIF(current_setting('app.current_user_id', true), '')::uuid IS NOT NULL
        AND NOT EXISTS (
            SELECT 1 FROM telefam_blocks b
            WHERE (b.blocker_id = follower_id AND b.blocked_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
               OR (b.blocker_id = target_id AND b.blocked_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
        )
    );

CREATE POLICY follows_self_insert ON telefam_follows
    FOR INSERT TO telefam_app_user
    WITH CHECK (follower_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY follows_self_delete ON telefam_follows
    FOR DELETE TO telefam_app_user
    USING (follower_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY nicknames_self_all ON telefam_nicknames
    FOR ALL TO telefam_app_user
    USING (owner_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (owner_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY blocks_self_all ON telefam_blocks
    FOR ALL TO telefam_app_user
    USING (blocker_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (blocker_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY reports_self_insert ON telefam_reports
    FOR INSERT TO telefam_app_user
    WITH CHECK (reporter_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY subscriptions_select ON telefam_subscriptions
    FOR SELECT TO telefam_app_user
    USING (NULLIF(current_setting('app.current_user_id', true), '')::uuid IS NOT NULL);

CREATE POLICY service_follows_all ON telefam_follows FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_nicknames_all ON telefam_nicknames FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_blocks_all ON telefam_blocks FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_reports_all ON telefam_reports FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_subscriptions_all ON telefam_subscriptions FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_bot_risk_all ON telefam_bot_risk_scores FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);

GRANT SELECT, INSERT, DELETE ON telefam_follows, telefam_blocks TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_nicknames TO telefam_app_user;
GRANT INSERT ON telefam_reports TO telefam_app_user;
GRANT SELECT ON telefam_subscriptions TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_follows, telefam_nicknames, telefam_blocks, telefam_reports, telefam_subscriptions, telefam_bot_risk_scores TO telefam_auth_service;

CREATE TABLE IF NOT EXISTS telefam_privacy_settings (
    user_id UUID PRIMARY KEY REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    who_can_screenshot TEXT NOT NULL DEFAULT 'ANYONE' CHECK (who_can_screenshot IN ('ANYONE', 'NOBODY')),
    last_seen TEXT NOT NULL DEFAULT 'ANYONE' CHECK (last_seen IN ('ANYONE', 'NOBODY')),
    online_indicators TEXT NOT NULL DEFAULT 'ANYONE' CHECK (online_indicators IN ('ANYONE', 'NOBODY')),
    typing_indicators TEXT NOT NULL DEFAULT 'ANYONE' CHECK (typing_indicators IN ('ANYONE', 'NOBODY')),
    delivery_status BOOLEAN NOT NULL DEFAULT TRUE,
    read_receipt BOOLEAN NOT NULL DEFAULT TRUE,
    forward_message TEXT NOT NULL DEFAULT 'ANYONE' CHECK (forward_message IN ('ANYONE', 'NOBODY')),
    copy_messages TEXT NOT NULL DEFAULT 'ANYONE' CHECK (copy_messages IN ('ANYONE', 'NOBODY')),
    save_media TEXT NOT NULL DEFAULT 'ANYONE' CHECK (save_media IN ('ANYONE', 'NOBODY')),
    message_request BOOLEAN NOT NULL DEFAULT TRUE,
    call_permission TEXT NOT NULL DEFAULT 'ANYONE' CHECK (call_permission IN ('ANYONE', 'NOBODY')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE telefam_privacy_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_privacy_settings FORCE ROW LEVEL SECURITY;

CREATE POLICY privacy_self_all ON telefam_privacy_settings
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY service_privacy_all ON telefam_privacy_settings
    FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);

GRANT SELECT, INSERT, UPDATE ON telefam_privacy_settings TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_privacy_settings TO telefam_auth_service;

CREATE TABLE IF NOT EXISTS telefam_signal_key_bundles (
    user_id UUID PRIMARY KEY REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    registration_id INTEGER NOT NULL,
    device_id INTEGER NOT NULL DEFAULT 1,
    identity_key_b64 TEXT NOT NULL,
    signed_prekey_id INTEGER NOT NULL,
    signed_prekey_b64 TEXT NOT NULL,
    signed_prekey_sig_b64 TEXT NOT NULL,
    kyber_prekey_id INTEGER NOT NULL,
    kyber_prekey_b64 TEXT NOT NULL,
    kyber_prekey_sig_b64 TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_signal_prekeys (
    user_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    prekey_id INTEGER NOT NULL,
    prekey_b64 TEXT NOT NULL,
    consumed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (user_id, prekey_id)
);

CREATE TABLE IF NOT EXISTS telefam_signal_backups (
    user_id UUID PRIMARY KEY REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    sealed_backup_b64 TEXT NOT NULL,
    backup_version INTEGER NOT NULL DEFAULT 1,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS telefam_chat_settings (
    owner_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    peer_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    muted_until_epoch_sec BIGINT NOT NULL DEFAULT 0,
    disappearing_seconds BIGINT NOT NULL DEFAULT 0 CHECK (disappearing_seconds IN (0, 86400, 604800, 2592000)),
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    is_locked BOOLEAN NOT NULL DEFAULT FALSE,
    request_status TEXT NOT NULL DEFAULT 'NONE' CHECK (request_status IN ('NONE', 'ACCEPTED', 'DECLINED')),
    cleared_before_epoch_sec BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (owner_id, peer_id),
    CHECK (owner_id <> peer_id)
);

-- Stores strictly Signal Protocol ciphertexts; zero plaintext message content ever touches the database.
CREATE TABLE IF NOT EXISTS telefam_messages (
    message_id TEXT PRIMARY KEY,
    client_msg_id TEXT NOT NULL,
    sender_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    recipient_id UUID NOT NULL REFERENCES telefam_users(user_id) ON DELETE CASCADE,
    ciphertext_b64 TEXT NOT NULL,
    ciphertext_type INTEGER NOT NULL CHECK (ciphertext_type IN (2, 3)),
    sender_device_id INTEGER NOT NULL DEFAULT 1,
    reply_to_message_id TEXT,
    disappearing_seconds BIGINT NOT NULL DEFAULT 0 CHECK (disappearing_seconds IN (0, 86400, 604800, 2592000)),
    expires_at TIMESTAMPTZ,
    delivery_state TEXT NOT NULL DEFAULT 'SENT' CHECK (delivery_state IN ('SENT', 'DELIVERED', 'READ')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (sender_id <> recipient_id)
);

CREATE INDEX IF NOT EXISTS idx_telefam_messages_pair_time ON telefam_messages(sender_id, recipient_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_telefam_messages_recipient_state ON telefam_messages(recipient_id, delivery_state);
CREATE INDEX IF NOT EXISTS idx_telefam_prekeys_unconsumed ON telefam_signal_prekeys(user_id, prekey_id) WHERE consumed = FALSE;

ALTER TABLE telefam_signal_key_bundles ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_signal_key_bundles FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_signal_prekeys ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_signal_prekeys FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_signal_backups ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_signal_backups FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_chat_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_chat_settings FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_messages ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_messages FORCE ROW LEVEL SECURITY;

-- Public key bundles can be fetched by authenticated non-blocked peers for X3DH/PQXDH session establishment.
CREATE POLICY signal_bundles_non_blocked_select ON telefam_signal_key_bundles
    FOR SELECT TO telefam_app_user
    USING (
        NULLIF(current_setting('app.current_user_id', true), '')::uuid IS NOT NULL
        AND NOT EXISTS (
            SELECT 1 FROM telefam_blocks b
            WHERE (b.blocker_id = user_id AND b.blocked_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
               OR (b.blocker_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid AND b.blocked_id = user_id)
        )
    );

CREATE POLICY signal_bundles_self_write ON telefam_signal_key_bundles
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY signal_backups_self_all ON telefam_signal_backups
    FOR ALL TO telefam_app_user
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (user_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY chat_settings_self_all ON telefam_chat_settings
    FOR ALL TO telefam_app_user
    USING (owner_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (owner_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY messages_participant_select ON telefam_messages
    FOR SELECT TO telefam_app_user
    USING (
        sender_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid
        OR recipient_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid
    );

CREATE POLICY messages_sender_insert ON telefam_messages
    FOR INSERT TO telefam_app_user
    WITH CHECK (sender_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY messages_recipient_receipt_update ON telefam_messages
    FOR UPDATE TO telefam_app_user
    USING (recipient_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid)
    WITH CHECK (delivery_state IN ('DELIVERED', 'READ'));

CREATE POLICY messages_sender_delete ON telefam_messages
    FOR DELETE TO telefam_app_user
    USING (sender_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid);

CREATE POLICY service_signal_bundles_all ON telefam_signal_key_bundles FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_signal_prekeys_all ON telefam_signal_prekeys FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_signal_backups_all ON telefam_signal_backups FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_chat_settings_all ON telefam_chat_settings FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);
CREATE POLICY service_messages_all ON telefam_messages FOR ALL TO telefam_auth_service USING (TRUE) WITH CHECK (TRUE);

GRANT SELECT, INSERT, UPDATE ON telefam_signal_key_bundles, telefam_signal_backups, telefam_chat_settings TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_messages TO telefam_app_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON telefam_signal_key_bundles, telefam_signal_prekeys, telefam_signal_backups, telefam_chat_settings, telefam_messages TO telefam_auth_service;



