-- 添加工单处理员账号和处理员信息
-- 密码统一为: 123456 (MD5加密后)
-- 账号格式: 名字拼音@1

-- ==================== 1. 产品质量问题 ====================
INSERT INTO user (username, password, email, role) VALUES ('zhangwei@1', 'e10adc3949ba59abbe56e057f20f883e', 'zhangwei@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '张伟', '质量控制部', '产品质量问题', 15, 0, 1, 4.8, 0 FROM user WHERE username = 'zhangwei@1';

INSERT INTO user (username, password, email, role) VALUES ('lina@1', 'e10adc3949ba59abbe56e057f20f883e', 'lina@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '李娜', '质量控制部', '产品质量问题', 15, 0, 1, 4.6, 0 FROM user WHERE username = 'lina@1';

-- ==================== 2. 退换货服务 ====================
INSERT INTO user (username, password, email, role) VALUES ('wangfang@1', 'e10adc3949ba59abbe56e057f20f883e', 'wangfang@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '王芳', '客户服务部', '退换货服务', 20, 0, 1, 4.7, 0 FROM user WHERE username = 'wangfang@1';

INSERT INTO user (username, password, email, role) VALUES ('liuqiang@1', 'e10adc3949ba59abbe56e057f20f883e', 'liuqiang@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '刘强', '客户服务部', '退换货服务', 20, 0, 1, 4.5, 0 FROM user WHERE username = 'liuqiang@1';

-- ==================== 3. 维修服务 ====================
INSERT INTO user (username, password, email, role) VALUES ('chenming@1', 'e10adc3949ba59abbe56e057f20f883e', 'chenming@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '陈明', '技术支持部', '维修服务', 12, 0, 1, 4.9, 0 FROM user WHERE username = 'chenming@1';

INSERT INTO user (username, password, email, role) VALUES ('zhaoli@1', 'e10adc3949ba59abbe56e057f20f883e', 'zhaoli@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '赵丽', '技术支持部', '维修服务', 12, 0, 1, 4.7, 0 FROM user WHERE username = 'zhaoli@1';

-- ==================== 4. 使用指导 ====================
INSERT INTO user (username, password, email, role) VALUES ('sunwei@1', 'e10adc3949ba59abbe56e057f20f883e', 'sunwei@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '孙伟', '培训部', '使用指导', 18, 0, 1, 4.6, 0 FROM user WHERE username = 'sunwei@1';

INSERT INTO user (username, password, email, role) VALUES ('zhoumin@1', 'e10adc3949ba59abbe56e057f20f883e', 'zhoumin@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '周敏', '培训部', '使用指导', 18, 0, 1, 4.5, 0 FROM user WHERE username = 'zhoumin@1';

-- ==================== 5. 物流配送 ====================
INSERT INTO user (username, password, email, role) VALUES ('wugang@1', 'e10adc3949ba59abbe56e057f20f883e', 'wugang@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '吴刚', '物流管理部', '物流配送', 25, 0, 1, 4.4, 0 FROM user WHERE username = 'wugang@1';

INSERT INTO user (username, password, email, role) VALUES ('zhenghong@1', 'e10adc3949ba59abbe56e057f20f883e', 'zhenghong@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '郑红', '物流管理部', '物流配送', 25, 0, 1, 4.3, 0 FROM user WHERE username = 'zhenghong@1';

-- ==================== 6. 售后服务态度 ====================
INSERT INTO user (username, password, email, role) VALUES ('fengjie@1', 'e10adc3949ba59abbe56e057f20f883e', 'fengjie@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '冯杰', '客户服务部', '售后服务态度', 20, 0, 1, 4.8, 0 FROM user WHERE username = 'fengjie@1';

INSERT INTO user (username, password, email, role) VALUES ('chulin@1', 'e10adc3949ba59abbe56e057f20f883e', 'chulin@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '褚琳', '客户服务部', '售后服务态度', 20, 0, 1, 4.7, 0 FROM user WHERE username = 'chulin@1';

-- ==================== 7. 价格与费用 ====================
INSERT INTO user (username, password, email, role) VALUES ('weihua@1', 'e10adc3949ba59abbe56e057f20f883e', 'weihua@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '卫华', '财务部', '价格与费用', 15, 0, 1, 4.6, 0 FROM user WHERE username = 'weihua@1';

INSERT INTO user (username, password, email, role) VALUES ('jiangli@1', 'e10adc3949ba59abbe56e057f20f883e', 'jiangli@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '蒋丽', '财务部', '价格与费用', 15, 0, 1, 4.5, 0 FROM user WHERE username = 'jiangli@1';

-- ==================== 8. 保修政策 ====================
INSERT INTO user (username, password, email, role) VALUES ('shenqiang@1', 'e10adc3949ba59abbe56e057f20f883e', 'shenqiang@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '沈强', '售后服务部', '保修政策', 18, 0, 1, 4.7, 0 FROM user WHERE username = 'shenqiang@1';

INSERT INTO user (username, password, email, role) VALUES ('hanmei@1', 'e10adc3949ba59abbe56e057f20f883e', 'hanmei@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '韩梅', '售后服务部', '保修政策', 18, 0, 1, 4.6, 0 FROM user WHERE username = 'hanmei@1';

-- ==================== 9. 投诉与建议 ====================
INSERT INTO user (username, password, email, role) VALUES ('yangtao@1', 'e10adc3949ba59abbe56e057f20f883e', 'yangtao@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '杨涛', '客户关系部', '投诉与建议', 15, 0, 1, 4.9, 0 FROM user WHERE username = 'yangtao@1';

INSERT INTO user (username, password, email, role) VALUES ('zhujing@1', 'e10adc3949ba59abbe56e057f20f883e', 'zhujing@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '朱静', '客户关系部', '投诉与建议', 15, 0, 1, 4.8, 0 FROM user WHERE username = 'zhujing@1';

-- ==================== 10. 配件与耗材 ====================
INSERT INTO user (username, password, email, role) VALUES ('qinfeng@1', 'e10adc3949ba59abbe56e057f20f883e', 'qinfeng@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '秦峰', '配件管理部', '配件与耗材', 20, 0, 1, 4.5, 0 FROM user WHERE username = 'qinfeng@1';

INSERT INTO user (username, password, email, role) VALUES ('youfang@1', 'e10adc3949ba59abbe56e057f20f883e', 'youfang@example.com', 'HANDLER');
INSERT INTO ticket_handler (user_id, name, department, specialty, max_tickets, current_tickets, is_available, rating, completed_count) SELECT id, '尤芳', '配件管理部', '配件与耗材', 20, 0, 1, 4.4, 0 FROM user WHERE username = 'youfang@1';
