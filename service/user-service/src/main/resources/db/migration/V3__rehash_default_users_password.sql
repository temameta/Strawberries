-- Демонстрационные пользователи: BCrypt cost 10 вместо более медленного cost 12.
-- Пароль обоих пользователей: "password".
UPDATE users
SET password_hash = '$2a$10$Z2LKwKWBtGw8.je.9hOk7u57w97z7Wxlk5yfhcSYcKKbCl2tAw0le'
WHERE email IN ('user@strawberries.org', 'admin@strawberries.org');
