-- A single administrator so the catalogue can be managed on a fresh database.
-- The hash below is BCrypt(cost 12) of 'ChangeMe123!'. It is a local-development
-- credential only: the compose stack overrides it and production seeds its own.

INSERT INTO users (email, password_hash, full_name, enabled)
VALUES (
    'admin@shopflow.local',
    '$2a$12$eImiTXuWVxfM37uY4JANjQ.M8a9cOEMw7LZS2Q.bPxnq1N0N1pWSu',
    'ShopFlow Administrator',
    TRUE
)
ON CONFLICT DO NOTHING;

INSERT INTO user_roles (user_id, role)
SELECT id, 'ADMIN' FROM users WHERE email = 'admin@shopflow.local'
ON CONFLICT DO NOTHING;

INSERT INTO user_roles (user_id, role)
SELECT id, 'CUSTOMER' FROM users WHERE email = 'admin@shopflow.local'
ON CONFLICT DO NOTHING;
