INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174000', 'John Doe', 'john.doe@example.com', '1 Demo Road', DATE '1990-02-01', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174000' OR email='john.doe@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174001', 'Demo 01', 'demo01@example.com', '2 Demo Road', DATE '1990-02-02', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174001' OR email='demo01@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174002', 'Demo 02', 'demo02@example.com', '3 Demo Road', DATE '1990-02-03', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174002' OR email='demo02@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174003', 'Demo 03', 'demo03@example.com', '4 Demo Road', DATE '1990-02-04', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174003' OR email='demo03@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174004', 'Demo 04', 'demo04@example.com', '5 Demo Road', DATE '1990-02-05', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174004' OR email='demo04@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174005', 'Demo 05', 'demo05@example.com', '6 Demo Road', DATE '1990-02-06', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174005' OR email='demo05@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174006', 'Demo 06', 'demo06@example.com', '7 Demo Road', DATE '1990-02-07', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174006' OR email='demo06@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174007', 'Demo 07', 'demo07@example.com', '8 Demo Road', DATE '1990-02-08', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174007' OR email='demo07@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174008', 'Demo 08', 'demo08@example.com', '9 Demo Road', DATE '1990-02-09', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174008' OR email='demo08@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174009', 'Demo 09', 'demo09@example.com', '10 Demo Road', DATE '1990-02-10', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174009' OR email='demo09@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174010', 'Demo 10', 'demo10@example.com', '11 Demo Road', DATE '1990-02-11', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174010' OR email='demo10@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174011', 'Demo 11', 'demo11@example.com', '12 Demo Road', DATE '1990-02-12', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174011' OR email='demo11@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174012', 'Demo 12', 'demo12@example.com', '13 Demo Road', DATE '1990-02-13', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174012' OR email='demo12@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174013', 'Demo 13', 'demo13@example.com', '14 Demo Road', DATE '1990-02-14', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174013' OR email='demo13@example.com');
INSERT INTO patient (id,name,email,address,date_of_birth,registered_date)
SELECT '123e4567-e89b-12d3-a456-426614174014', 'Demo 14', 'demo14@example.com', '15 Demo Road', DATE '1990-02-15', DATE '2024-01-10'
WHERE NOT EXISTS (SELECT 1 FROM patient WHERE id='123e4567-e89b-12d3-a456-426614174014' OR email='demo14@example.com');
