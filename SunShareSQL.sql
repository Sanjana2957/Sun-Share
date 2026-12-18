use sunshare_db;
SELECT id, name, role FROM users;

SELECT id, installation_name, user_id FROM installations;

SELECT id, reading_date, status, installation_id
FROM energy_readings;
SELECT * FROM reading_reviews;

INSERT INTO reading_reviews
(decision, remarks, reviewed_at, reading_id, coordinator_id)
VALUES
('APPROVED', 'Generation reading verified', NOW(), 1, 5),
('REJECTED', 'Consumption reading requires correction', NOW(), 2, 5),
('APPROVED', 'Reading details verified', NOW(), 3, 5),
('REJECTED', 'Submitted values need verification', NOW(), 4, 5),
('APPROVED', 'Installation reading verified', NOW(), 5, 5);

UPDATE energy_readings
SET status = CASE id
    WHEN 1 THEN 'APPROVED'
    WHEN 2 THEN 'REJECTED'
    WHEN 3 THEN 'APPROVED'
    WHEN 4 THEN 'REJECTED'
    WHEN 5 THEN 'APPROVED'
END
WHERE id IN (1, 2, 3, 4, 5);


INSERT INTO community_posts
(title, content, created_at, user_id)
VALUES
('Solar Energy Benefits',
 'Solar energy helps reduce electricity bills and supports clean energy production.',
 NOW(), 2),

('Save Electricity at Home',
 'Switch off unused lights and electrical appliances to reduce energy consumption.',
 NOW(), 3),

('Community Solar Project',
 'Community solar installations allow multiple households to benefit from renewable energy.',
 NOW(), 4),

('Renewable Energy Awareness',
 'Using renewable energy helps reduce dependence on conventional energy sources.',
 NOW(), 5),

('Energy Saving Tips',
 'Use energy-efficient appliances and make better use of natural sunlight.',
 NOW(), 6);



 INSERT INTO notifications
(title, message, is_read, created_at, user_id)
VALUES
('Reading Approved',
 'Your solar energy reading has been approved by the coordinator.',
 false, NOW(), 2),

('Reading Rejected',
 'Your submitted energy reading requires correction.',
 false, NOW(), 3),

('Community Update',
 'A new renewable energy awareness post has been published.',
 false, NOW(), 4),

('Solar Reading Verified',
 'Your installation energy reading has been verified.',
 true, NOW(), 6),

('Energy Saving Tips',
 'Check the community board for new energy-saving suggestions.',
 false, NOW(), 2);

 DESCRIBE emission_factors;


 INSERT INTO emission_factors
(effective_date, factor_value, region, source, unit)
VALUES
('2026-01-01', 0.70, 'Andhra Pradesh',
 'DEMO DATA - Replace with verified source', 'kg CO2/kWh'),

('2026-01-01', 0.72, 'Telangana',
 'DEMO DATA - Replace with verified source', 'kg CO2/kWh'),

('2026-01-01', 0.68, 'Karnataka',
 'DEMO DATA - Replace with verified source', 'kg CO2/kWh'),

('2026-01-01', 0.75, 'Tamil Nadu',
 'DEMO DATA - Replace with verified source', 'kg CO2/kWh'),

('2026-01-01', 0.73, 'Maharashtra',
 'DEMO DATA - Replace with verified source', 'kg CO2/kWh');


 SELECT 'Users' AS table_name, COUNT(*) AS total FROM users
UNION ALL
SELECT 'Installations', COUNT(*) FROM installations
UNION ALL
SELECT 'Energy Readings', COUNT(*) FROM energy_readings
UNION ALL
SELECT 'Reading Reviews', COUNT(*) FROM reading_reviews
UNION ALL
SELECT 'Community Posts', COUNT(*) FROM community_posts
UNION ALL
SELECT 'Notifications', COUNT(*) FROM notifications
UNION ALL
SELECT 'Emission Factors', COUNT(*) FROM emission_factors;