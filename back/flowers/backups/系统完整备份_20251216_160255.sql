-- 梦幻花坊数据库备份
-- 备份时间: 2025-12-16T16:02:55.389
-- 备份类型: 完整备份

-- 系统设置表数据
INSERT INTO system_settings (setting_key, setting_value, setting_group, description) VALUES
('basic.shopName', '梦幻花坊', 'basic', '店铺名称'),
('basic.shopPhone', '888-8888-888', 'basic', '联系电话'),
('basic.shopEmail', 'mY@dreamflower.com', 'basic', '客服邮箱'),
('basic.businessHours', '08:00 - 22:00', 'basic', '营业时间'),
('basic.shopAddress', '广东省清远市清城区东城街道中宿路34号', 'basic', '店铺地址'),
('basic.shopDescription', '专业提供各类鲜花、花束、花篮定制服务，为您传递美好情感。', 'basic', '店铺描述'),
('basic.deliveryRange', '10', 'basic', '配送范围（公里）'),
('basic.deliveryFee', '5', 'basic', '配送费用'),
('basic.freeDeliveryThreshold', '199', 'basic', '免费配送门槛'),
('basic.deliveryTime', '2', 'basic', '配送时间（小时）');

-- 备份记录表结构
CREATE TABLE IF NOT EXISTS backup_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    backup_name VARCHAR(200) NOT NULL,
    backup_type VARCHAR(50),
    file_path VARCHAR(500),
    file_size BIGINT,
    status VARCHAR(20),
    description TEXT,
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);
