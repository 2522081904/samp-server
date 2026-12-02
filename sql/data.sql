-- =============================================================
-- 智慧农业综合管理平台（SAMP）初始化数据
-- 依赖 schema.sql 先执行。密码统一 BCrypt（强度 10）
-- 演示账号：admin/admin123、farmer01/Agri@2026
-- =============================================================
SET NAMES utf8mb4;

-- ----------------------------
-- 租户
-- ----------------------------
INSERT INTO sys_tenant (id, tenant_code, tenant_name, contact_name, contact_phone, status) VALUES
(1,'T0001','重庆工程学院智慧农业示范基地','余友红','13800001001',1),
(2,'T0002','璧山蔬菜产业园','黄瑛琦','13800001002',1);

-- ----------------------------
-- 角色：4 个
-- ----------------------------
INSERT INTO sys_role (id, role_code, role_name, data_scope, remark) VALUES
(1,'ADMIN','超级管理员','ALL','平台全部权限'),
(2,'OPS','运维人员','ALL','设备与策略运维'),
(3,'FARMER','种植农户','SELF','本人地块农事作业'),
(4,'SUPERVISOR','监管人员','ALL','告警处置与报表查看');

-- ----------------------------
-- 权限：菜单 29 条 + 按钮 22 条 = 51 条
-- ----------------------------
INSERT INTO sys_permission (id, parent_id, perm_code, perm_name, perm_type, path, sort_no) VALUES
-- 菜单权限（29）
(1,0,'menu:dashboard','工作台','MENU','/dashboard',1),
(2,0,'menu:iot','设备与遥测','MENU','/iot',2),
(3,2,'menu:iot:device','设备台账','MENU','/iot/devices',1),
(4,2,'menu:iot:telemetry','遥测数据','MENU','/iot/telemetry',2),
(5,0,'menu:control','控制与策略','MENU','/control',3),
(6,5,'menu:control:command','控制日志','MENU','/control/logs',1),
(7,5,'menu:control:strategy','联动策略','MENU','/control/strategies',2),
(8,0,'menu:gis','地块与 GIS','MENU','/gis',4),
(9,8,'menu:gis:plot','地块管理','MENU','/gis/plots',1),
(10,0,'menu:farm','农事管理','MENU','/farm',5),
(11,10,'menu:farm:plan','农事计划','MENU','/farm/plans',1),
(12,10,'menu:farm:order','农事工单','MENU','/farm/orders',2),
(13,0,'menu:supply','农资管理','MENU','/supply',6),
(14,13,'menu:supply:item','农资台账','MENU','/supply/items',1),
(15,13,'menu:supply:record','出入库记录','MENU','/supply/records',2),
(16,13,'menu:supply:pesticide','农药使用','MENU','/supply/pesticide',3),
(17,0,'menu:harvest','采收管理','MENU','/harvest',7),
(18,17,'menu:harvest:batch','采收批次','MENU','/harvest/batches',1),
(19,0,'menu:trace','溯源管理','MENU','/trace',8),
(20,19,'menu:trace:code','溯源码','MENU','/trace/codes',1),
(21,19,'menu:trace:inspect','检测报告','MENU','/trace/inspect',2),
(22,0,'menu:alarm','告警中心','MENU','/alarm',9),
(23,0,'menu:analysis','数据分析','MENU','/analysis',10),
(24,23,'menu:analysis:diagnose','AI 识别','MENU','/analysis/diagnose',1),
(25,23,'menu:analysis:report','报表导出','MENU','/analysis/report',2),
(26,0,'menu:trade','产销订单','MENU','/trade',11),
(27,0,'menu:system','系统管理','MENU','/system',12),
(28,27,'menu:system:user','用户管理','MENU','/system/users',1),
(29,27,'menu:system:role','角色权限','MENU','/system/roles',2),
-- 按钮权限（22）
(30,3,'btn:iot:device:add','新增设备','BUTTON','/api/v1/devices',1),
(31,3,'btn:iot:device:edit','编辑设备','BUTTON','/api/v1/devices/*',2),
(32,4,'btn:iot:telemetry:query','查询遥测','BUTTON','/api/v1/telemetry/*',1),
(33,6,'btn:control:log:query','查询控制日志','BUTTON','/api/v1/control/logs',1),
(34,7,'btn:control:strategy:add','新增策略','BUTTON','/api/v1/strategies',1),
(35,2,'btn:iot:control','设备控制','BUTTON','/api/v1/devices/*/commands',3),
(36,9,'btn:gis:plot:add','新增地块','BUTTON','/api/v1/plots',1),
(37,11,'btn:farm:plan:add','新增计划','BUTTON','/api/v1/farm/plans',1),
(38,12,'btn:farm:order:checkin','工单打卡','BUTTON','/api/v1/farm/orders/*/checkin',1),
(39,14,'btn:supply:item:add','新增农资','BUTTON','/api/v1/supplies',1),
(40,15,'btn:supply:record:out','农资出库','BUTTON','/api/v1/supplies/outbound',2),
(41,16,'btn:supply:pesticide:add','农药登记','BUTTON','/api/v1/pesticide/records',1),
(42,18,'btn:harvest:batch:add','批次登记','BUTTON','/api/v1/harvest/batches',1),
(43,20,'btn:trace:code:gen','生成溯源码','BUTTON','/api/v1/trace/codes',1),
(44,21,'btn:trace:inspect:add','检测录入','BUTTON','/api/v1/inspect/reports',1),
(45,22,'btn:alarm:handle','告警处置','BUTTON','/api/v1/alarms/*/handle',1),
(46,24,'btn:analysis:diagnose','发起识别','BUTTON','/api/v1/ai/diagnose',1),
(47,25,'btn:analysis:report','报表导出','BUTTON','/api/v1/reports/export',1),
(48,26,'btn:trade:ship','订单发货','BUTTON','/api/v1/orders/*/ship',1),
(49,28,'btn:system:user:add','新增用户','BUTTON','/api/v1/users',1),
(50,28,'btn:system:user:query','查询用户','BUTTON','/api/v1/users',2),
(51,29,'btn:system:role:grant','角色授权','BUTTON','/api/v1/roles/*/permissions',1);

-- ----------------------------
-- 用户：5 名组员 + 3 个演示账号 = 8 个
-- ----------------------------
INSERT INTO sys_user (id, tenant_id, username, password, real_name, phone, email, status) VALUES
(1,1,'admin','$2a$10$1FvCtWyUy7nAGrGHQwhUneo/XsJwMzBUx3ry19BbOkCCHB/Hm/rae','系统管理员','13800000001','admin@cqgc.edu.cn',1),
(2,1,'yuyouhong','$2a$10$nu0PQa9Whf.b1a.qqqxtbuaKiRmcZiBZfMyQIbkzMVwsIHpI7nd0y','余友红','13800000002','yuyouhong@cqgc.edu.cn',1),
(3,1,'xiongdao','$2a$10$nu0PQa9Whf.b1a.qqqxtbuaKiRmcZiBZfMyQIbkzMVwsIHpI7nd0y','熊焘','13800000003','xiongdao@cqgc.edu.cn',1),
(4,1,'huangyingqi','$2a$10$nu0PQa9Whf.b1a.qqqxtbuaKiRmcZiBZfMyQIbkzMVwsIHpI7nd0y','黄瑛琦','13800000004','huangyingqi@cqgc.edu.cn',1),
(5,1,'goujiajun','$2a$10$nu0PQa9Whf.b1a.qqqxtbuaKiRmcZiBZfMyQIbkzMVwsIHpI7nd0y','勾佳俊','13800000005','goujiajun@cqgc.edu.cn',1),
(6,1,'ningyuan','$2a$10$nu0PQa9Whf.b1a.qqqxtbuaKiRmcZiBZfMyQIbkzMVwsIHpI7nd0y','宁远','13800000006','ningyuan@cqgc.edu.cn',1),
(7,1,'farmer01','$2a$10$nu0PQa9Whf.b1a.qqqxtbuaKiRmcZiBZfMyQIbkzMVwsIHpI7nd0y','菜农一号','13800000007','farmer01@cqgc.edu.cn',1),
(8,1,'ops01','$2a$10$ernIDLeWZ4J1ycHYiQPaguB/9sRzfhGeIwMcnOH033EY5f1Ia2uT.','运维一号','13800000008','ops01@cqgc.edu.cn',1),
(9,1,'sup01','$2a$10$0HOmFdKBDDIqch43tCO6KO.KlyL9hy1k9KFHYqvG7KVEPSLiZXxea','监管一号','13800000009','sup01@cqgc.edu.cn',1);

-- ----------------------------
-- 用户角色
-- ----------------------------
INSERT INTO sys_user_role (user_id, role_id) VALUES
(1,1),(2,1),(3,2),(4,4),(5,2),(6,4),(7,3),(8,2),(9,4);

-- ----------------------------
-- 角色权限：ADMIN 全部；OPS 设备/控制/告警；FARMER 农事/农资/采收；SUPERVISOR 告警/分析/地块
-- ----------------------------
INSERT INTO sys_role_permission (role_id, perm_id)
SELECT 1, id FROM sys_permission WHERE del_flag = 0;
INSERT INTO sys_role_permission (role_id, perm_id) VALUES
(2,1),(2,2),(2,3),(2,4),(2,5),(2,6),(2,7),(2,22),(2,30),(2,31),(2,32),(2,33),(2,34),(2,35),(2,45),
(3,1),(3,8),(3,9),(3,10),(3,11),(3,12),(3,13),(3,14),(3,15),(3,16),(3,17),(3,18),(3,36),(3,37),(3,38),(3,39),(3,40),(3,41),(3,42),
(4,1),(4,8),(4,9),(4,19),(4,20),(4,21),(4,22),(4,23),(4,24),(4,25),(4,44),(4,45),(4,46),(4,47);

-- ----------------------------
-- 开放接口应用
-- ----------------------------
INSERT INTO sys_open_app (id, app_key, app_secret, app_name, scope, status) VALUES
(1,'AK20261201','SK20261201G02SAMP','第三方追溯平台','trace:push',1);

-- ----------------------------
-- 指标字典
-- ----------------------------
INSERT INTO iot_metric (metric_code, metric_name, unit, value_min, value_max) VALUES
('TEMP','空气温度','℃',10.00,35.00),
('HUMI','空气湿度','%',40.00,85.00),
('SOIL_TEMP','土壤温度','℃',8.00,30.00),
('SOIL_MOIST','土壤湿度','%',25.00,70.00),
('LIGHT','光照强度','lux',200.00,60000.00),
('CO2','二氧化碳','ppm',350.00,1200.00);

-- ----------------------------
-- 地块：6 块
-- ----------------------------
INSERT INTO farm_plot (id, plot_code, plot_name, area_mu, crop, soil_type, longitude, latitude, boundary, manager_id, status) VALUES
(1,'P001','1号棚',2.50,'番茄','壤土',106.551200,29.563100,'[[106.5510,29.5628],[106.5515,29.5628],[106.5515,29.5634],[106.5510,29.5634]]',3,1),
(2,'P002','2号棚',2.80,'黄瓜','壤土',106.552400,29.563200,'[[106.5522,29.5629],[106.5527,29.5629],[106.5527,29.5635],[106.5522,29.5635]]',3,1),
(3,'P003','3号棚',3.20,'番茄','沙壤土',106.553600,29.563300,'[[106.5534,29.5630],[106.5539,29.5630],[106.5539,29.5636],[106.5534,29.5636]]',4,1),
(4,'P004','4号棚',2.10,'辣椒','黏壤土',106.554800,29.563400,'[[106.5546,29.5631],[106.5551,29.5631],[106.5551,29.5637],[106.5546,29.5637]]',5,1),
(5,'P005','5号露地',5.60,'白菜','壤土',106.556000,29.563500,'[[106.5558,29.5632],[106.5563,29.5632],[106.5563,29.5638],[106.5558,29.5638]]',6,1),
(6,'P006','6号棚',1.90,'草莓','沙壤土',106.557200,29.563600,'[[106.5570,29.5633],[106.5575,29.5633],[106.5575,29.5639],[106.5570,29.5639]]',7,1);

-- ----------------------------
-- 设备：12 台（8 传感器 + 3 执行器 + 1 网关）
-- ----------------------------
INSERT INTO iot_device (id, device_code, device_name, device_type, plot_id, model, online, status, last_online_at) VALUES
(1,'DEV-TEMP-001','1号棚温湿度传感器','SENSOR',1,'SHT30',1,'NORMAL','2026-12-02 08:55:00'),
(2,'DEV-SOIL-001','1号棚土壤传感器','SENSOR',1,'RS-SOIL-4',1,'NORMAL','2026-12-02 08:55:10'),
(3,'DEV-TEMP-002','2号棚温湿度传感器','SENSOR',2,'SHT30',1,'NORMAL','2026-12-02 08:54:30'),
(4,'DEV-SOIL-002','2号棚土壤传感器','SENSOR',2,'RS-SOIL-4',0,'FAULT','2026-12-01 21:12:00'),
(5,'DEV-TEMP-003','3号棚温湿度传感器','SENSOR',3,'SHT30',1,'NORMAL','2026-12-02 08:56:00'),
(6,'DEV-LIGHT-001','3号棚光照传感器','SENSOR',3,'BH1750',1,'NORMAL','2026-12-02 08:56:05'),
(7,'DEV-TEMP-004','5号露地气象站','SENSOR',5,'WS-600',1,'NORMAL','2026-12-02 08:50:00'),
(8,'DEV-CO2-001','6号棚二氧化碳传感器','SENSOR',6,'MH-Z19',1,'NORMAL','2026-12-02 08:56:20'),
(9,'DEV-IRR-001','1号棚灌溉阀','ACTUATOR',1,'VALVE-2W',1,'NORMAL','2026-12-02 08:56:30'),
(10,'DEV-FAN-001','3号棚通风机','ACTUATOR',3,'FAN-380',1,'NORMAL','2026-12-02 08:56:35'),
(11,'DEV-IRR-002','4号棚灌溉阀','ACTUATOR',4,'VALVE-2W',1,'MAINTAIN','2026-12-02 07:30:00'),
(12,'DEV-GW-001','基地网关','GATEWAY',1,'GW-4G-8',1,'NORMAL','2026-12-02 08:56:40');

-- ----------------------------
-- 安全锁：4号棚灌溉阀处于检修锁定
-- ----------------------------
INSERT INTO ctl_safety_lock (device_id, lock_type, lock_reason, operator_id, lock_time, release_time) VALUES
(11,'MAINTAIN','阀门检修中，禁止远程下发',8,'2026-12-02 07:30:00',NULL),
(4,'SAFETY','土壤传感器故障待更换',8,'2026-12-01 21:15:00',NULL);

-- ----------------------------
-- 联动策略
-- ----------------------------
INSERT INTO ctl_strategy (strategy_name, plot_id, device_id, metric_code, operator, threshold, action, action_params, enabled, create_by) VALUES
('1号棚高温自动通风',1,9,'TEMP','GT',32.00,'START','{"duration":15}',1,3),
('1号棚土壤缺水灌溉',1,9,'SOIL_MOIST','LT',28.00,'START','{"duration":10}',1,3),
('3号棚高温通风',3,10,'TEMP','GT',33.00,'START','{"duration":20}',1,3),
('6号棚低温保温',6,10,'TEMP','LT',12.00,'STOP','{"duration":0}',0,3);

-- ----------------------------
-- 控制指令 + 控制日志
-- ----------------------------
INSERT INTO ctl_command (id, command_no, device_id, plot_id, action, params, status, command_source, request_id, operator_id, sent_at, ack_at) VALUES
(1,'CMD20261201001',9,1,'START','{"duration":15}','ACKED','MANUAL','req-seed-0001',3,'2026-12-01 09:10:00','2026-12-01 09:10:06'),
(2,'CMD20261201002',10,3,'START','{"duration":20}','ACKED','STRATEGY','req-seed-0002',3,'2026-12-01 13:20:00','2026-12-01 13:20:05'),
(3,'CMD20261201003',9,1,'STOP','{}','ACKED','MANUAL','req-seed-0003',3,'2026-12-01 09:25:00','2026-12-01 09:25:04'),
(4,'CMD20261202001',10,3,'START','{"duration":20}','SENT','MANUAL','req-seed-0004',8,'2026-12-02 08:10:00',NULL),
(5,'CMD20261202002',9,1,'SET','{"duration":12}','FAILED','MANUAL','req-seed-0005',8,'2026-12-02 08:20:00','2026-12-02 08:20:30');

INSERT INTO ctl_log (command_id, device_id, action, result, detail, operator_id, log_time) VALUES
(1,9,'START','SUCCESS','阀门开启 15 分钟',3,'2026-12-01 09:10:06'),
(2,10,'START','SUCCESS','通风机启动 20 分钟',3,'2026-12-01 13:20:05'),
(3,9,'STOP','SUCCESS','阀门关闭',3,'2026-12-01 09:25:04'),
(4,10,'START','SENT','指令已下发等待回执',8,'2026-12-02 08:10:00'),
(5,9,'SET','FAIL','设备未响应，超时',8,'2026-12-02 08:20:30');

-- ----------------------------
-- 农事计划 + 工单
-- ----------------------------
INSERT INTO farm_plan (id, plan_no, plan_name, plot_id, crop, work_type, plan_start, plan_end, owner_id, status, remark) VALUES
(1,'PL20261101','1号棚番茄整枝',1,'番茄','PRUNE','2026-11-01','2026-11-05',7,'DONE','主枝整枝，去除侧芽'),
(2,'PL20261115','3号棚番茄追肥',3,'番茄','FERTILIZE','2026-11-15','2026-11-16',7,'DONE','复合肥 15kg'),
(3,'PL20261201','2号棚黄瓜采收',2,'黄瓜','HARVEST','2026-12-01','2026-12-03',7,'RUNNING','第二茬采收'),
(4,'PL20261202','5号露地白菜灌溉',5,'白菜','IRRIGATE','2026-12-02','2026-12-02',7,'PENDING','滴灌 2 小时');

INSERT INTO farm_order (id, order_no, plan_id, plot_id, work_type, worker_id, status, checkin_at, checkin_lng, checkin_lat, finish_at) VALUES
(1,'WO20261101001',1,1,'PRUNE',7,'DONE','2026-11-01 08:05:00',106.551234,29.563101,'2026-11-01 11:30:00'),
(2,'WO20261115001',2,3,'FERTILIZE',7,'DONE','2026-11-15 07:58:00',106.553620,29.563310,'2026-11-15 10:10:00'),
(3,'WO20261201001',3,2,'HARVEST',7,'RUNNING','2026-12-01 07:45:00',106.552411,29.563205,NULL),
(4,'WO20261202001',4,5,'IRRIGATE',7,'PENDING',NULL,NULL,NULL,NULL);

-- ----------------------------
-- 农资台账 + 出入库
-- ----------------------------
INSERT INTO sup_item (id, item_code, item_name, category, spec, unit, stock_qty, warn_qty, price_fen) VALUES
(1,'SI001','复合肥（15-15-15）','FERTILIZER','25kg/袋','袋',120.00,20.00,8600),
(2,'SI002','尿素','FERTILIZER','40kg/袋','袋',45.00,15.00,9800),
(3,'SI003','吡虫啉可湿性粉剂','PESTICIDE','100g/袋','袋',60.00,10.00,1500),
(4,'SI004','代森锰锌可湿性粉剂','PESTICIDE','500g/袋','袋',8.00,10.00,3200),
(5,'SI005','番茄种子（金棚1号）','SEED','20g/袋','袋',30.00,5.00,4500);

INSERT INTO sup_record (record_no, item_id, biz_type, qty, plot_id, operator_id, remark, record_time) VALUES
('SR20261115001',1,'OUT',15.00,3,7,'3号棚番茄追肥','2026-11-15 07:30:00'),
('SR20261201001',3,'OUT',4.00,1,7,'1号棚蚜虫防治','2026-12-01 08:00:00'),
('SR20261201002',4,'IN',8.00,NULL,8,'采购入库','2026-12-01 14:00:00');

-- ----------------------------
-- 农药使用记录
-- ----------------------------
INSERT INTO sup_pesticide (record_no, plot_id, batch_id, item_id, pesticide_name, dosage, dilution, safety_days, spray_date, operator_id) VALUES
('PR20261120001',1,NULL,3,'吡虫啉可湿性粉剂','40g/亩','2000倍',7,'2026-11-20',7),
('PR20261125001',3,NULL,4,'代森锰锌可湿性粉剂','150g/亩','600倍',10,'2026-11-25',7);

-- ----------------------------
-- 采收批次：3 个
-- ----------------------------
INSERT INTO trc_batch (id, batch_no, plot_id, crop, harvest_date, qty_kg, quality_grade, status, operator_id) VALUES
(1,'HC20261101-01',1,'番茄','2026-11-01',1250.00,'A','NORMAL',5),
(2,'HC20261115-01',1,'番茄','2026-11-15',980.50,'A','NORMAL',5),
(3,'HC20261201-01',3,'番茄','2026-12-01',1420.00,'B','NORMAL',5);

-- ----------------------------
-- 溯源码：每批次 1 个
-- ----------------------------
INSERT INTO trc_code (trace_code, batch_id, qr_url, status, scan_count, expire_date) VALUES
('AG202611010012301',1,'https://trace.samp.local/q/AG202611010012301','ACTIVE',12,'2027-11-01'),
('AG202611150012302',2,'https://trace.samp.local/q/AG202611150012302','ACTIVE',5,'2027-11-15'),
('AG202612010012303',3,'https://trace.samp.local/q/AG202612010012303','ACTIVE',0,'2027-12-01');

-- ----------------------------
-- 检测报告
-- ----------------------------
INSERT INTO trc_inspect (report_no, batch_id, item, result, value_text, standard, agency, inspect_date) VALUES
('IR20261101001',1,'农残','合格','0.012 mg/kg','≤0.5 mg/kg','重庆农产品质量检测中心','2026-11-02'),
('IR20261101002',1,'重金属镉','合格','0.021 mg/kg','≤0.05 mg/kg','重庆农产品质量检测中心','2026-11-02'),
('IR20261115001',2,'农残','合格','0.008 mg/kg','≤0.5 mg/kg','重庆农产品质量检测中心','2026-11-16'),
('IR20261201001',3,'农残','合格','0.031 mg/kg','≤0.5 mg/kg','璧山区农产品检测站','2026-12-02');

-- ----------------------------
-- 告警：5 条
-- ----------------------------
INSERT INTO alr_alarm (alarm_no, target_type, target_id, alarm_type, level, content, status, handle_by, handle_at, handle_note, alarm_time) VALUES
('AL20261201001','DEVICE',4,'FAULT','CRITICAL','2号棚土壤传感器离线，最后上报 21:12',  'HANDLED',8,'2026-12-01 22:00:00','已派单更换','2026-12-01 21:20:00'),
('AL20261201002','DEVICE',11,'FAULT','WARN','4号棚灌溉阀进入检修状态','OPEN',NULL,NULL,NULL,'2026-12-02 07:31:00'),
('AL20261202001','PLOT',1,'THRESHOLD','WARN','1号棚空气温度 34.2℃ 超过阈值 32℃','OPEN',NULL,NULL,NULL,'2026-12-02 08:12:00'),
('AL20261202002','PLOT',6,'THRESHOLD','INFO','6号棚二氧化碳浓度 1280ppm 偏高','OPEN',NULL,NULL,NULL,'2026-12-02 08:30:00'),
('AL20261202003','PLOT',5,'THRESHOLD','WARN','5号露地土壤湿度 22% 低于阈值 25%','HANDLED',9,'2026-12-02 08:40:00','已通知灌溉','2026-12-02 08:35:00');

-- ----------------------------
-- 订单：2 个
-- ----------------------------
INSERT INTO ord_order (id, order_no, batch_id, customer, contact_phone, qty_kg, amount_fen, status, ship_at, express_no) VALUES
(1,'OD20261120001',1,'重庆永辉超市','023-68880001',500.00,450000,'PAID',NULL,NULL),
(2,'OD20261125001',2,'璧山学校食堂','023-68880002',300.00,270000,'SHIPPED','2026-11-26 09:00:00','SF1234567890');

-- ----------------------------
-- AI 识别记录
-- ----------------------------
INSERT INTO anl_diagnosis (diagnosis_no, plot_id, crop, image_url, symptom, disease_code, disease_name, confidence, suggestion, operator_id) VALUES
('DG20261124001',1,'番茄','https://img.samp.local/d/001.jpg','叶片出现褐色斑点，边缘黄化','T_LATE_BLIGHT','番茄晚疫病',92.50,'及时清除病叶，喷施代森锰锌','6');

-- ----------------------------
-- 遥测：每台有数据的设备最近 24 条（2 小时一条，覆盖 2026-11-30 08:00 ~ 2026-12-02 08:00）
-- 用存储过程批量生成，避免手工插入上千行
-- ----------------------------
DROP PROCEDURE IF EXISTS gen_telemetry;
DELIMITER $$
CREATE PROCEDURE gen_telemetry()
BEGIN
  DECLARE v_dev INT DEFAULT 0;
  DECLARE v_i INT DEFAULT 0;
  DECLARE v_t DATETIME;
  DECLARE v_base DECIMAL(10,2);
  DECLARE v_amp DECIMAL(10,2);
  DECLARE v_metric VARCHAR(32);
  DECLARE v_unit VARCHAR(16);
  DECLARE dev_cursor CURSOR FOR
    SELECT id FROM iot_device WHERE device_type = 'SENSOR' AND del_flag = 0;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_dev = -1;
  OPEN dev_cursor;
  read_loop: LOOP
    FETCH dev_cursor INTO v_dev;
    IF v_dev = -1 THEN LEAVE read_loop; END IF;
    -- 每台传感器轮转 3 个指标
    SET v_i = 0;
    WHILE v_i < 24 DO
      SET v_t = DATE_SUB('2026-12-02 08:00:00', INTERVAL v_i * 2 HOUR);
      -- 温度类
      SET v_metric = 'TEMP'; SET v_unit = '℃';
      INSERT INTO iot_telemetry (device_id, plot_id, metric_code, metric_value, unit, collect_time)
        SELECT v_dev, plot_id, v_metric, ROUND(18 + (v_dev % 5) + (v_i % 7) * 0.6, 1), v_unit, v_t
        FROM iot_device WHERE id = v_dev;
      SET v_metric = 'HUMI'; SET v_unit = '%';
      INSERT INTO iot_telemetry (device_id, plot_id, metric_code, metric_value, unit, collect_time)
        SELECT v_dev, plot_id, v_metric, ROUND(62 + (v_dev % 6) - (v_i % 5) * 1.2, 1), v_unit, v_t
        FROM iot_device WHERE id = v_dev;
      SET v_metric = 'SOIL_MOIST'; SET v_unit = '%';
      INSERT INTO iot_telemetry (device_id, plot_id, metric_code, metric_value, unit, collect_time)
        SELECT v_dev, plot_id, v_metric, ROUND(33 + (v_dev % 4) + (v_i % 3) * 0.8, 1), v_unit, v_t
        FROM iot_device WHERE id = v_dev;
      SET v_i = v_i + 1;
    END WHILE;
  END LOOP;
  CLOSE dev_cursor;
END$$
DELIMITER ;
CALL gen_telemetry();
DROP PROCEDURE IF EXISTS gen_telemetry;
