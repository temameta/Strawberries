-- Пароли: BCrypt-хэш строки "password"
INSERT INTO users (id, first_name, email, phone, password_hash, role, active, created_at)
VALUES
    (gen_random_uuid(), 'Admin',   'admin@strawberries.org', '+70000000001',
     '$2a$12$AQQlWxCpzi9uXtDWLufAHOApl8iQ/18UorLAKad8JkMiU4P9ICg1e', 'ADMIN', TRUE, now()),
    (gen_random_uuid(), 'Regular', 'user@strawberries.org',  '+70000000002',
     '$2a$12$AQQlWxCpzi9uXtDWLufAHOApl8iQ/18UorLAKad8JkMiU4P9ICg1e', 'USER',  TRUE, now())
ON CONFLICT DO NOTHING;