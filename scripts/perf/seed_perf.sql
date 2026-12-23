-- realrec-mall 性能基线与优化对比测试数据（MySQL 8）
-- 目标数据量：users 2000、products 5000、behaviors 100000
-- 说明：在 DataSeeder 已写入 40 用户/60 商品/513 行为的基础上追加，重复执行前先清空追加数据。
SET SESSION cte_max_recursion_depth = 300000;

-- 1) 商品补齐到 5000 条
INSERT INTO products (name, category_key, category, tags, price, original_price, description, rating, sales, color, created_at)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 4940
)
SELECT
    CONCAT('压测商品-', LPAD(n, 5, '0')),
    ELT(1 + MOD(n, 8), 'commute', 'coffee', 'kitchen', 'home', 'sport', 'digital', 'care', 'pet'),
    ELT(1 + MOD(n, 8), '通勤出行', '咖啡茶饮', '厨房小电', '家居收纳', '运动户外', '数码办公', '个护清洁', '宠物生活'),
    ELT(1 + MOD(n, 4), '压测,批量', '压测,性能', '压测,索引', '压测,窗口'),
    19 + MOD(n, 380),
    29 + MOD(n, 480),
    '性能压测用商品数据，不参与真实业务展示。',
    4.0 + MOD(n, 10) / 10,
    100 + MOD(n, 900),
    ELT(1 + MOD(n, 8), '#315C6B', '#8A5A3B', '#B45A3C', '#6E7B52', '#3F6B4F', '#42506B', '#7A5B6E', '#A8793F'),
    DATE_SUB(NOW(), INTERVAL MOD(n, 90) DAY)
FROM seq;

-- 2) 用户补齐到 2000 条（复用 demo 账号的 BCrypt 口令，便于登录压测）
INSERT INTO users (username, password_hash, nickname, avatar_color, bio, created_at)
WITH RECURSIVE seq(n) AS (
    SELECT 5
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 2000
)
SELECT
    CONCAT('p', LPAD(n, 4, '0')),
    (SELECT password_hash FROM users WHERE username = 'demo'),
    CONCAT('压测用户', n),
    ELT(1 + MOD(n, 8), '#E23D28', '#315C6B', '#6E7B52', '#8A5A3B', '#7A5B6E', '#42506B', '#A8793F', '#3F6B4F'),
    '性能压测账号',
    DATE_SUB(NOW(), INTERVAL MOD(n, 120) DAY)
FROM seq;

-- 3) 行为补齐到 100000 条：2000 用户 × 约 50 条，时间落在近 30 天
INSERT INTO behaviors (user_id, product_id, type, source, created_at)
WITH RECURSIVE seq(n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < 99500
)
SELECT
    1 + MOD(n * 7919, 2000),
    1 + MOD(n * 104729, 5000),
    ELT(1 + MOD(n * 31, 10), 'VIEW', 'VIEW', 'CLICK', 'CLICK', 'FAVORITE', 'VIEW', 'CLICK', 'VIEW', 'FAVORITE', 'DISLIKE'),
    ELT(1 + MOD(n, 4), 'home', 'detail', 'search', 'category'),
    DATE_SUB(NOW(), INTERVAL MOD(n * 13, 43200) MINUTE)
FROM seq;

SELECT 'products' AS t, COUNT(*) AS n FROM products
UNION ALL SELECT 'users', COUNT(*) FROM users
UNION ALL SELECT 'behaviors', COUNT(*) FROM behaviors;
