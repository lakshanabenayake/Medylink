INSERT INTO users (id,email,password,role)
SELECT '223e4567-e89b-12d3-a456-426614174006','testuser@test.com','$2b$12$BPfN4LkK.yXPihwlM1yz/OVHj4t1/3kvHBDiIgoNfQEeNoCEEgy/W','ADMIN'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE email='testuser@test.com' OR id='223e4567-e89b-12d3-a456-426614174006');
