-- The service connects as Railway's DATABASE_USER and switches to these roles
-- for every transaction. Run this migration as the database owner/admin user.
GRANT telefam_auth_service, telefam_app_user TO CURRENT_USER;
