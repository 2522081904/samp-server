-- =============================================================
-- 智慧农业综合管理平台（SAMP）数据库脚本
-- 项目组：第2组（G02）  数据库：MySQL 8.0.28  字符集：utf8mb4
-- 说明：所有表含 id / create_time / update_time / del_flag
-- =============================================================
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- 1. 租户表
-- ----------------------------
DROP TABLE IF EXISTS sys_tenant;
CREATE TABLE sys_tenant (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  tenant_code  VARCHAR(32)  NOT NULL COMMENT '租户编码',
  tenant_name  VARCHAR(100) NOT NULL COMMENT '租户名称',
  contact_name VARCHAR(50)  DEFAULT NULL COMMENT '联系人',
  contact_phone VARCHAR(20) DEFAULT NULL COMMENT '联系电话',
  status       TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除 0正常 1删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_code (tenant_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户表';

-- ----------------------------
-- 2. 用户表
-- ----------------------------
DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  tenant_id     BIGINT       NOT NULL COMMENT '租户ID',
  username      VARCHAR(50)  NOT NULL COMMENT '登录账号',
  password      VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码',
  real_name     VARCHAR(50)  NOT NULL COMMENT '姓名',
  phone         VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
  email         VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
  status        TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  login_fail_count INT       NOT NULL DEFAULT 0 COMMENT '连续登录失败次数',
  lock_until    DATETIME     DEFAULT NULL COMMENT '锁定截止时间',
  last_login_at DATETIME     DEFAULT NULL COMMENT '最后登录时间',
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (tenant_id, username),
  KEY idx_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户表';

-- ----------------------------
-- 3. 角色表
-- ----------------------------
DROP TABLE IF EXISTS sys_role;
CREATE TABLE sys_role (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_code   VARCHAR(32)  NOT NULL COMMENT '角色编码 ADMIN/OPS/FARMER/SUPERVISOR',
  role_name   VARCHAR(50)  NOT NULL COMMENT '角色名称',
  data_scope  VARCHAR(16)  NOT NULL DEFAULT 'SELF' COMMENT '数据范围 ALL/SELF',
  remark      VARCHAR(200) DEFAULT NULL COMMENT '备注',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色表';

-- ----------------------------
-- 4. 权限表
-- ----------------------------
DROP TABLE IF EXISTS sys_permission;
CREATE TABLE sys_permission (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父权限ID 0为根',
  perm_code   VARCHAR(64)  NOT NULL COMMENT '权限码',
  perm_name   VARCHAR(50)  NOT NULL COMMENT '权限名称',
  perm_type   VARCHAR(16)  NOT NULL COMMENT '类型 MENU/BUTTON',
  path        VARCHAR(128) DEFAULT NULL COMMENT '路由或资源路径',
  sort_no     INT          NOT NULL DEFAULT 0 COMMENT '排序',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_perm_code (perm_code),
  KEY idx_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='权限表';

-- ----------------------------
-- 5. 用户角色关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_role;
CREATE TABLE sys_user_role (
  id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id     BIGINT   NOT NULL COMMENT '用户ID',
  role_id     BIGINT   NOT NULL COMMENT '角色ID',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_role (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户角色关联表';

-- ----------------------------
-- 6. 角色权限关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_role_permission;
CREATE TABLE sys_role_permission (
  id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_id     BIGINT   NOT NULL COMMENT '角色ID',
  perm_id     BIGINT   NOT NULL COMMENT '权限ID',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_perm (role_id, perm_id),
  KEY idx_perm (perm_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色权限关联表';

-- ----------------------------
-- 7. 开放接口应用表
-- ----------------------------
DROP TABLE IF EXISTS sys_open_app;
CREATE TABLE sys_open_app (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  app_key      VARCHAR(64)  NOT NULL COMMENT '应用标识',
  app_secret   VARCHAR(128) NOT NULL COMMENT '签名密钥',
  app_name     VARCHAR(100) NOT NULL COMMENT '应用名称',
  scope        VARCHAR(200) DEFAULT NULL COMMENT '授权范围',
  status       TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '状态 1启用 0吊销',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_app_key (app_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='开放接口应用表';

-- ----------------------------
-- 8. 幂等记录表
-- ----------------------------
DROP TABLE IF EXISTS sys_request_log;
CREATE TABLE sys_request_log (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  request_id    VARCHAR(64)  NOT NULL COMMENT 'X-Request-Id',
  request_uri   VARCHAR(200) NOT NULL COMMENT '请求路径',
  biz_result    VARCHAR(500) DEFAULT NULL COMMENT '首次响应摘要',
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_request_id (request_id),
  KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='幂等记录表';

-- ----------------------------
-- 9. 指标字典表
-- ----------------------------
DROP TABLE IF EXISTS iot_metric;
CREATE TABLE iot_metric (
  id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
  metric_code  VARCHAR(32) NOT NULL COMMENT '指标编码 TEMP/HUMI/SOIL_TEMP/SOIL_MOIST/LIGHT/CO2',
  metric_name  VARCHAR(50) NOT NULL COMMENT '指标名称',
  unit         VARCHAR(16) DEFAULT NULL COMMENT '单位',
  value_min    DECIMAL(10,2) DEFAULT NULL COMMENT '正常下限',
  value_max    DECIMAL(10,2) DEFAULT NULL COMMENT '正常上限',
  create_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_metric_code (metric_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='指标字典表';

-- ----------------------------
-- 10. 地块表
-- ----------------------------
DROP TABLE IF EXISTS farm_plot;
CREATE TABLE farm_plot (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  plot_code   VARCHAR(32)  NOT NULL COMMENT '地块编码',
  plot_name   VARCHAR(50)  NOT NULL COMMENT '地块名称',
  area_mu     DECIMAL(10,2) NOT NULL DEFAULT 0 COMMENT '面积（亩）',
  crop        VARCHAR(50)  DEFAULT NULL COMMENT '当前作物',
  soil_type   VARCHAR(32)  DEFAULT NULL COMMENT '土壤类型',
  longitude   DECIMAL(10,6) DEFAULT NULL COMMENT '经度',
  latitude    DECIMAL(10,6) DEFAULT NULL COMMENT '纬度',
  boundary    TEXT         DEFAULT NULL COMMENT 'GIS 边界（JSON 顶点数组）',
  manager_id  BIGINT       DEFAULT NULL COMMENT '负责人',
  status      TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '状态 1正常 0停用',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_plot_code (plot_code),
  KEY idx_crop (crop)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='地块表';

-- ----------------------------
-- 11. 设备台账表
-- ----------------------------
DROP TABLE IF EXISTS iot_device;
CREATE TABLE iot_device (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  device_code  VARCHAR(64)  NOT NULL COMMENT '设备编号',
  device_name  VARCHAR(64)  NOT NULL COMMENT '设备名称',
  device_type  VARCHAR(32)  NOT NULL COMMENT '类型 SENSOR/ACTUATOR/GATEWAY',
  plot_id      BIGINT       DEFAULT NULL COMMENT '所属地块',
  model        VARCHAR(64)  DEFAULT NULL COMMENT '型号',
  online       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '在线 1在线 0离线',
  status       VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT '状态 NORMAL/FAULT/MAINTAIN',
  last_online_at DATETIME   DEFAULT NULL COMMENT '最后在线时间',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_device_code (device_code),
  KEY idx_plot (plot_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备台账表';

-- ----------------------------
-- 12. 遥测数据表
-- ----------------------------
DROP TABLE IF EXISTS iot_telemetry;
CREATE TABLE iot_telemetry (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  device_id   BIGINT       NOT NULL COMMENT '设备ID',
  plot_id     BIGINT       DEFAULT NULL COMMENT '地块ID（冗余）',
  metric_code VARCHAR(32)  NOT NULL COMMENT '指标编码',
  metric_value DECIMAL(10,2) NOT NULL COMMENT '指标值',
  unit        VARCHAR(16)  DEFAULT NULL COMMENT '单位',
  collect_time DATETIME    NOT NULL COMMENT '采集时间',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  KEY idx_device_time (device_id, collect_time),
  KEY idx_plot_metric_time (plot_id, metric_code, collect_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='遥测数据表';

-- ----------------------------
-- 13. 安全锁表
-- ----------------------------
DROP TABLE IF EXISTS ctl_safety_lock;
CREATE TABLE ctl_safety_lock (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  device_id   BIGINT       NOT NULL COMMENT '设备ID',
  lock_type   VARCHAR(16)  NOT NULL DEFAULT 'MAINTAIN' COMMENT '锁类型 MAINTAIN/SAFETY/MANUAL',
  lock_reason VARCHAR(200) DEFAULT NULL COMMENT '锁定原因',
  operator_id BIGINT       DEFAULT NULL COMMENT '操作人',
  lock_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '锁定时间',
  release_time DATETIME    DEFAULT NULL COMMENT '解除时间，NULL 表示仍锁定',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  KEY idx_device (device_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='安全锁表';

-- ----------------------------
-- 14. 联动策略表
-- ----------------------------
DROP TABLE IF EXISTS ctl_strategy;
CREATE TABLE ctl_strategy (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  strategy_name VARCHAR(100) NOT NULL COMMENT '策略名称',
  plot_id      BIGINT       DEFAULT NULL COMMENT '适用地块',
  device_id    BIGINT       DEFAULT NULL COMMENT '目标设备',
  metric_code  VARCHAR(32)  NOT NULL COMMENT '触发指标',
  operator     VARCHAR(8)   NOT NULL DEFAULT 'GT' COMMENT 'GT/LT',
  threshold    DECIMAL(10,2) NOT NULL COMMENT '阈值',
  action       VARCHAR(16)  NOT NULL COMMENT '动作 START/STOP/SET',
  action_params VARCHAR(200) DEFAULT NULL COMMENT '动作参数 JSON',
  enabled      TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '启用 1/0',
  create_by    BIGINT       DEFAULT NULL COMMENT '创建人',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  KEY idx_plot (plot_id),
  KEY idx_device (device_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='联动策略表';

-- ----------------------------
-- 15. 控制指令表
-- ----------------------------
DROP TABLE IF EXISTS ctl_command;
CREATE TABLE ctl_command (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  command_no   VARCHAR(32)  NOT NULL COMMENT '指令编号',
  device_id    BIGINT       NOT NULL COMMENT '设备ID',
  plot_id      BIGINT       DEFAULT NULL COMMENT '地块ID',
  action       VARCHAR(16)  NOT NULL COMMENT 'START/STOP/SET',
  params       VARCHAR(500) DEFAULT NULL COMMENT '参数 JSON',
  status       VARCHAR(16)  NOT NULL DEFAULT 'SENT' COMMENT 'SENT/ACKED/FAILED',
  command_source VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT 'MANUAL/STRATEGY',
  request_id   VARCHAR(64)  DEFAULT NULL COMMENT '幂等键',
  operator_id  BIGINT       DEFAULT NULL COMMENT '操作人',
  sent_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下发时间',
  ack_at       DATETIME     DEFAULT NULL COMMENT '回执时间',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_command_no (command_no),
  KEY idx_device_time (device_id, sent_at),
  KEY idx_request (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='控制指令表';

-- ----------------------------
-- 16. 控制日志表
-- ----------------------------
DROP TABLE IF EXISTS ctl_log;
CREATE TABLE ctl_log (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  command_id  BIGINT       NOT NULL COMMENT '指令ID',
  device_id   BIGINT       NOT NULL COMMENT '设备ID',
  action      VARCHAR(16)  NOT NULL COMMENT '动作',
  result      VARCHAR(16)  NOT NULL DEFAULT 'SENT' COMMENT '结果 SENT/SUCCESS/FAIL',
  detail      VARCHAR(500) DEFAULT NULL COMMENT '明细',
  operator_id BIGINT       DEFAULT NULL COMMENT '操作人',
  log_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '日志时间',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  KEY idx_command (command_id),
  KEY idx_device_time (device_id, log_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='控制日志表';

-- ----------------------------
-- 17. 农事计划表
-- ----------------------------
DROP TABLE IF EXISTS farm_plan;
CREATE TABLE farm_plan (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  plan_no      VARCHAR(32)  NOT NULL COMMENT '计划编号',
  plan_name    VARCHAR(100) NOT NULL COMMENT '计划名称',
  plot_id      BIGINT       NOT NULL COMMENT '地块ID',
  crop         VARCHAR(50)  DEFAULT NULL COMMENT '作物',
  work_type    VARCHAR(32)  NOT NULL COMMENT '作业类型 SOW/FERTILIZE/IRRIGATE/SPRAY/HARVEST',
  plan_start   DATE         NOT NULL COMMENT '计划开始',
  plan_end     DATE         DEFAULT NULL COMMENT '计划结束',
  owner_id     BIGINT       DEFAULT NULL COMMENT '负责人',
  status       VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/DONE',
  remark       VARCHAR(500) DEFAULT NULL COMMENT '备注',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_plan_no (plan_no),
  KEY idx_plot (plot_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农事计划表';

-- ----------------------------
-- 18. 农事工单表
-- ----------------------------
DROP TABLE IF EXISTS farm_order;
CREATE TABLE farm_order (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_no     VARCHAR(32)  NOT NULL COMMENT '工单编号',
  plan_id      BIGINT       DEFAULT NULL COMMENT '所属计划',
  plot_id      BIGINT       NOT NULL COMMENT '地块ID',
  work_type    VARCHAR(32)  NOT NULL COMMENT '作业类型',
  worker_id    BIGINT       DEFAULT NULL COMMENT '作业人',
  status       VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/DONE',
  checkin_at   DATETIME     DEFAULT NULL COMMENT '打卡时间',
  checkin_lng  DECIMAL(10,6) DEFAULT NULL COMMENT '打卡经度',
  checkin_lat  DECIMAL(10,6) DEFAULT NULL COMMENT '打卡纬度',
  checkin_photo VARCHAR(200) DEFAULT NULL COMMENT '打卡照片',
  finish_at    DATETIME     DEFAULT NULL COMMENT '完成时间',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_plan (plan_id),
  KEY idx_worker (worker_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农事工单表';

-- ----------------------------
-- 19. 农资台账表
-- ----------------------------
DROP TABLE IF EXISTS sup_item;
CREATE TABLE sup_item (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  item_code   VARCHAR(32)  NOT NULL COMMENT '农资编码',
  item_name   VARCHAR(100) NOT NULL COMMENT '农资名称',
  category    VARCHAR(32)  NOT NULL COMMENT '类别 SEED/FERTILIZER/PESTICIDE',
  spec        VARCHAR(64)  DEFAULT NULL COMMENT '规格',
  unit        VARCHAR(16)  NOT NULL DEFAULT '袋' COMMENT '单位',
  stock_qty   DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '库存数量',
  warn_qty    DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '预警数量',
  price_fen   INT          NOT NULL DEFAULT 0 COMMENT '单价（分）',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_item_code (item_code),
  KEY idx_category (category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农资台账表';

-- ----------------------------
-- 20. 农资出入库记录表
-- ----------------------------
DROP TABLE IF EXISTS sup_record;
CREATE TABLE sup_record (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  record_no   VARCHAR(32)  NOT NULL COMMENT '单据号',
  item_id     BIGINT       NOT NULL COMMENT '农资ID',
  biz_type    VARCHAR(16)  NOT NULL COMMENT 'IN/OUT',
  qty         DECIMAL(12,2) NOT NULL COMMENT '数量',
  plot_id     BIGINT       DEFAULT NULL COMMENT '用途地块',
  operator_id BIGINT       DEFAULT NULL COMMENT '操作人',
  remark      VARCHAR(500) DEFAULT NULL COMMENT '备注',
  record_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '业务时间',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_record_no (record_no),
  KEY idx_item (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农资出入库记录表';

-- ----------------------------
-- 21. 农药使用记录表
-- ----------------------------
DROP TABLE IF EXISTS sup_pesticide;
CREATE TABLE sup_pesticide (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  record_no      VARCHAR(32)  NOT NULL COMMENT '记录编号',
  plot_id        BIGINT       NOT NULL COMMENT '地块ID',
  batch_id       BIGINT       DEFAULT NULL COMMENT '采收批次',
  item_id        BIGINT       DEFAULT NULL COMMENT '农药农资ID',
  pesticide_name VARCHAR(100) NOT NULL COMMENT '农药名称',
  dosage         VARCHAR(50)  NOT NULL COMMENT '用量',
  dilution       VARCHAR(50)  DEFAULT NULL COMMENT '稀释倍数',
  safety_days    INT          NOT NULL DEFAULT 7 COMMENT '安全间隔期（天）',
  spray_date     DATE         NOT NULL COMMENT '施药日期',
  operator_id    BIGINT       DEFAULT NULL COMMENT '操作人',
  create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_pest_record_no (record_no),
  KEY idx_plot_date (plot_id, spray_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农药使用记录表';

-- ----------------------------
-- 22. 采收批次表
-- ----------------------------
DROP TABLE IF EXISTS trc_batch;
CREATE TABLE trc_batch (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  batch_no     VARCHAR(32)  NOT NULL COMMENT '批次号',
  plot_id      BIGINT       NOT NULL COMMENT '地块ID',
  crop         VARCHAR(50)  NOT NULL COMMENT '作物',
  harvest_date DATE         NOT NULL COMMENT '采收日期',
  qty_kg       DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '采收量（kg）',
  quality_grade VARCHAR(16) NOT NULL DEFAULT 'A' COMMENT '等级 A/B/C',
  status       VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL/RECALLED',
  operator_id  BIGINT       DEFAULT NULL COMMENT '登记人',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_batch_no (batch_no),
  KEY idx_plot (plot_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='采收批次表';

-- ----------------------------
-- 23. 溯源码表
-- ----------------------------
DROP TABLE IF EXISTS trc_code;
CREATE TABLE trc_code (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  trace_code  VARCHAR(32)  NOT NULL COMMENT '溯源码',
  batch_id    BIGINT       NOT NULL COMMENT '批次ID',
  qr_url      VARCHAR(200) DEFAULT NULL COMMENT '二维码地址',
  status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/VOID',
  scan_count  INT          NOT NULL DEFAULT 0 COMMENT '扫码次数',
  expire_date DATE         DEFAULT NULL COMMENT '有效期',
  request_id  VARCHAR(64)  DEFAULT NULL COMMENT '幂等键',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_trace_code (trace_code),
  KEY idx_batch (batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='溯源码表';

-- ----------------------------
-- 24. 检测报告表
-- ----------------------------
DROP TABLE IF EXISTS trc_inspect;
CREATE TABLE trc_inspect (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  report_no    VARCHAR(32)  NOT NULL COMMENT '报告编号',
  batch_id     BIGINT       NOT NULL COMMENT '批次ID',
  item         VARCHAR(64)  NOT NULL COMMENT '检测项目',
  result       VARCHAR(32)  NOT NULL COMMENT '检测结论 合格/不合格',
  value_text   VARCHAR(64)  DEFAULT NULL COMMENT '检测值',
  standard     VARCHAR(64)  DEFAULT NULL COMMENT '标准限值',
  agency       VARCHAR(100) DEFAULT NULL COMMENT '检测机构',
  inspect_date DATE         NOT NULL COMMENT '检测日期',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_report_no (report_no),
  KEY idx_batch (batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='检测报告表';

-- ----------------------------
-- 25. 开放接口上报回执表
-- ----------------------------
DROP TABLE IF EXISTS trc_push_receipt;
CREATE TABLE trc_push_receipt (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  receipt_no    VARCHAR(32)  NOT NULL COMMENT '回执号',
  app_key       VARCHAR(64)  NOT NULL COMMENT '应用标识',
  batch_no      VARCHAR(32)  NOT NULL COMMENT '批次号',
  received_count INT         NOT NULL DEFAULT 0 COMMENT '接收事件条数',
  body_hash     VARCHAR(128) DEFAULT NULL COMMENT '请求体摘要',
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_receipt_no (receipt_no),
  UNIQUE KEY uk_app_batch (app_key, batch_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='开放接口上报回执表';

-- ----------------------------
-- 26. 告警表
-- ----------------------------
DROP TABLE IF EXISTS alr_alarm;
CREATE TABLE alr_alarm (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  alarm_no     VARCHAR(32)  NOT NULL COMMENT '告警编号',
  target_type  VARCHAR(16)  NOT NULL COMMENT '目标类型 DEVICE/PLOT',
  target_id    BIGINT       NOT NULL COMMENT '目标ID',
  alarm_type   VARCHAR(32)  NOT NULL COMMENT '告警类型 THRESHOLD/OFFLINE/FAULT',
  level        VARCHAR(16)  NOT NULL DEFAULT 'WARN' COMMENT '级别 INFO/WARN/CRITICAL',
  content      VARCHAR(500) NOT NULL COMMENT '告警内容',
  status       VARCHAR(16)  NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/HANDLED/IGNORED',
  handle_by    BIGINT       DEFAULT NULL COMMENT '处置人',
  handle_at    DATETIME     DEFAULT NULL COMMENT '处置时间',
  handle_note  VARCHAR(500) DEFAULT NULL COMMENT '处置说明',
  alarm_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '告警时间',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_alarm_no (alarm_no),
  KEY idx_status_time (status, alarm_time),
  KEY idx_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='告警表';

-- ----------------------------
-- 27. 订单表
-- ----------------------------
DROP TABLE IF EXISTS ord_order;
CREATE TABLE ord_order (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  order_no     VARCHAR(32)  NOT NULL COMMENT '订单号',
  batch_id     BIGINT       DEFAULT NULL COMMENT '批次ID',
  customer     VARCHAR(100) NOT NULL COMMENT '客户名称',
  contact_phone VARCHAR(20) DEFAULT NULL COMMENT '联系电话',
  qty_kg       DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '数量（kg）',
  amount_fen   INT          NOT NULL DEFAULT 0 COMMENT '金额（分）',
  status       VARCHAR(16)  NOT NULL DEFAULT 'CREATED' COMMENT 'CREATED/PAID/SHIPPED/DONE/CANCELLED',
  ship_at      DATETIME     DEFAULT NULL COMMENT '发货时间',
  express_no   VARCHAR(64)  DEFAULT NULL COMMENT '物流单号',
  request_id   VARCHAR(64)  DEFAULT NULL COMMENT '幂等键',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_batch (batch_id),
  KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='订单表';

-- ----------------------------
-- 28. AI 识别记录表
-- ----------------------------
DROP TABLE IF EXISTS anl_diagnosis;
CREATE TABLE anl_diagnosis (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  diagnosis_no VARCHAR(32)  NOT NULL COMMENT '识别编号',
  plot_id      BIGINT       DEFAULT NULL COMMENT '地块ID',
  crop         VARCHAR(50)  DEFAULT NULL COMMENT '作物',
  image_url    VARCHAR(300) DEFAULT NULL COMMENT '图片地址',
  symptom      VARCHAR(500) DEFAULT NULL COMMENT '症状描述',
  disease_code VARCHAR(32)  DEFAULT NULL COMMENT '识别结果编码',
  disease_name VARCHAR(100) DEFAULT NULL COMMENT '识别结果名称',
  confidence   DECIMAL(5,2) DEFAULT NULL COMMENT '置信度',
  suggestion   VARCHAR(500) DEFAULT NULL COMMENT '防治建议',
  operator_id  BIGINT       DEFAULT NULL COMMENT '调用人',
  create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  del_flag     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (id),
  UNIQUE KEY uk_diagnosis_no (diagnosis_no),
  KEY idx_plot (plot_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 识别记录表';

SET FOREIGN_KEY_CHECKS = 1;
