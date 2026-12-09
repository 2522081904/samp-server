SET NAMES utf8mb4;

-- 地块：8 行（来源 db.js:plots）
DROP TABLE IF EXISTS `bff_plot`;
CREATE TABLE `bff_plot` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `short_name` VARCHAR(64) NULL COMMENT 'shortName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `variety` VARCHAR(64) NULL COMMENT 'variety',
  `area_mu` DECIMAL(18,6) NULL COMMENT 'areaMu',
  `greenhouse` TINYINT(1) NULL COMMENT 'greenhouse',
  `manager` VARCHAR(64) NULL COMMENT 'manager',
  `soil` VARCHAR(64) NULL COMMENT 'soil',
  `irrigation` VARCHAR(64) NULL COMMENT 'irrigation',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `center_json` TEXT NULL COMMENT 'center',
  `boundary_json` TEXT NULL COMMENT 'boundary',
  `address` VARCHAR(255) NULL COMMENT 'address',
  `updated_at` DATETIME NULL COMMENT 'updatedAt',
  `updated_by` VARCHAR(64) NULL COMMENT 'updatedBy',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_plot_biz_id (`biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='地块';

-- 设备：48 行（来源 db.js:devices）
DROP TABLE IF EXISTS `bff_device`;
CREATE TABLE `bff_device` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `type` VARCHAR(64) NULL COMMENT 'type',
  `type_name` VARCHAR(64) NULL COMMENT 'typeName',
  `category` VARCHAR(64) NULL COMMENT 'category',
  `category_name` VARCHAR(64) NULL COMMENT 'categoryName',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `online` TINYINT(1) NULL COMMENT 'online',
  `last_seen` DATETIME NULL COMMENT 'lastSeen',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `firmware` VARCHAR(64) NULL COMMENT 'firmware',
  `install_date` DATE NULL COMMENT 'installDate',
  `signal` BIGINT NULL COMMENT 'signal',
  `ip` VARCHAR(64) NULL COMMENT 'ip',
  `manufacturer` VARCHAR(64) NULL COMMENT 'manufacturer',
  `last_maintain_at` DATE NULL COMMENT 'lastMaintainAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_device_biz_id (`biz_id`),
  KEY idx_device_plot_id (`plot_id`),
  KEY idx_device_status (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='设备';

-- 告警：60 行（来源 db.js:alarms）
DROP TABLE IF EXISTS `bff_alarm`;
CREATE TABLE `bff_alarm` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `alarm_no` VARCHAR(64) NULL COMMENT 'alarmNo',
  `level` VARCHAR(64) NULL COMMENT 'level',
  `level_name` VARCHAR(64) NULL COMMENT 'levelName',
  `type` VARCHAR(64) NULL COMMENT 'type',
  `type_name` VARCHAR(64) NULL COMMENT 'typeName',
  `content` VARCHAR(255) NULL COMMENT 'content',
  `device_code` VARCHAR(64) NULL COMMENT 'deviceCode',
  `device_name` VARCHAR(64) NULL COMMENT 'deviceName',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `metric` VARCHAR(64) NULL COMMENT 'metric',
  `trigger_value` DECIMAL(18,6) NULL COMMENT 'triggerValue',
  `threshold` BIGINT NULL COMMENT 'threshold',
  `unit` VARCHAR(64) NULL COMMENT 'unit',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `handled_by` VARCHAR(64) NULL COMMENT 'handledBy',
  `handled_at` DATETIME NULL COMMENT 'handledAt',
  `handle_remark` VARCHAR(255) NULL COMMENT 'handleRemark',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_alarm_biz_id (`biz_id`),
  KEY idx_alarm_plot_id (`plot_id`),
  KEY idx_alarm_device_code (`device_code`),
  KEY idx_alarm_status (`status`),
  KEY idx_alarm_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='告警';

-- 农事计划：30 行（来源 db.js:farmPlans）
DROP TABLE IF EXISTS `bff_farm_plan`;
CREATE TABLE `bff_farm_plan` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `plan_no` VARCHAR(64) NULL COMMENT 'planNo',
  `title` VARCHAR(64) NULL COMMENT 'title',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `plan_date` DATE NULL COMMENT 'planDate',
  `start_time` TIME NULL COMMENT 'startTime',
  `end_time` TIME NULL COMMENT 'endTime',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `priority` VARCHAR(64) NULL COMMENT 'priority',
  `owner` VARCHAR(64) NULL COMMENT 'owner',
  `workers_json` TEXT NULL COMMENT 'workers',
  `remark` VARCHAR(255) NULL COMMENT 'remark',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `updated_at` DATETIME NULL COMMENT 'updatedAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_farm_plan_biz_id (`biz_id`),
  KEY idx_farm_plan_plot_id (`plot_id`),
  KEY idx_farm_plan_status (`status`),
  KEY idx_farm_plan_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农事计划';

-- 农事工单：30 行（来源 db.js:workOrders）
DROP TABLE IF EXISTS `bff_work_order`;
CREATE TABLE `bff_work_order` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `task_no` VARCHAR(64) NULL COMMENT 'taskNo',
  `plan_id` BIGINT NULL COMMENT 'planId',
  `plan_no` VARCHAR(64) NULL COMMENT 'planNo',
  `title` VARCHAR(64) NULL COMMENT 'title',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `assignee` VARCHAR(64) NULL COMMENT 'assignee',
  `assignee_phone` VARCHAR(64) NULL COMMENT 'assigneePhone',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `planned_at` DATETIME NULL COMMENT 'plannedAt',
  `checkin_at` DATETIME NULL COMMENT 'checkinAt',
  `finished_at` DATETIME NULL COMMENT 'finishedAt',
  `checkin_location` VARCHAR(255) NULL COMMENT 'checkinLocation',
  `content` VARCHAR(255) NULL COMMENT 'content',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_work_order_biz_id (`biz_id`),
  KEY idx_work_order_plot_id (`plot_id`),
  KEY idx_work_order_plan_id (`plan_id`),
  KEY idx_work_order_status (`status`),
  KEY idx_work_order_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农事工单';

-- 农资：20 行（来源 db.js:supplyItems）
DROP TABLE IF EXISTS `bff_supply_item`;
CREATE TABLE `bff_supply_item` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `category` VARCHAR(64) NULL COMMENT 'category',
  `category_name` VARCHAR(64) NULL COMMENT 'categoryName',
  `spec` VARCHAR(64) NULL COMMENT 'spec',
  `unit` VARCHAR(64) NULL COMMENT 'unit',
  `quantity` BIGINT NULL COMMENT 'quantity',
  `safety_stock` BIGINT NULL COMMENT 'safetyStock',
  `price` DECIMAL(18,6) NULL COMMENT 'price',
  `supplier` VARCHAR(64) NULL COMMENT 'supplier',
  `warehouse` VARCHAR(64) NULL COMMENT 'warehouse',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `expiry_date` DATE NULL COMMENT 'expiryDate',
  `updated_at` DATETIME NULL COMMENT 'updatedAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_supply_item_biz_id (`biz_id`),
  KEY idx_supply_item_status (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='农资';

-- 用药记录：30 行（来源 db.js:pesticideLogs）
DROP TABLE IF EXISTS `bff_pesticide_log`;
CREATE TABLE `bff_pesticide_log` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `log_no` VARCHAR(64) NULL COMMENT 'logNo',
  `pesticide_name` VARCHAR(64) NULL COMMENT 'pesticideName',
  `active_ingredient` VARCHAR(64) NULL COMMENT 'activeIngredient',
  `formulation` VARCHAR(64) NULL COMMENT 'formulation',
  `dilution` VARCHAR(64) NULL COMMENT 'dilution',
  `dose` DECIMAL(18,6) NULL COMMENT 'dose',
  `unit` VARCHAR(64) NULL COMMENT 'unit',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `applied_at` DATETIME NULL COMMENT 'appliedAt',
  `operator` VARCHAR(64) NULL COMMENT 'operator',
  `device_code` VARCHAR(64) NULL COMMENT 'deviceCode',
  `safe_interval_days` BIGINT NULL COMMENT 'safeIntervalDays',
  `withdraw_end_date` DATE NULL COMMENT 'withdrawEndDate',
  `remark` VARCHAR(255) NULL COMMENT 'remark',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_pesticide_log_biz_id (`biz_id`),
  KEY idx_pesticide_log_plot_id (`plot_id`),
  KEY idx_pesticide_log_device_code (`device_code`),
  KEY idx_pesticide_log_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用药记录';

-- 采收批次：18 行（来源 db.js:harvestBatches）
DROP TABLE IF EXISTS `bff_harvest_batch`;
CREATE TABLE `bff_harvest_batch` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `batch_no` VARCHAR(64) NULL COMMENT 'batchNo',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `variety` VARCHAR(64) NULL COMMENT 'variety',
  `harvest_date` DATE NULL COMMENT 'harvestDate',
  `quantity_kg` DECIMAL(18,6) NULL COMMENT 'quantityKg',
  `grade` VARCHAR(64) NULL COMMENT 'grade',
  `unit_price` DECIMAL(18,6) NULL COMMENT 'unitPrice',
  `operator` VARCHAR(64) NULL COMMENT 'operator',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `trace_code_count` BIGINT NULL COMMENT 'traceCodeCount',
  `remark` VARCHAR(255) NULL COMMENT 'remark',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_harvest_batch_biz_id (`biz_id`),
  KEY idx_harvest_batch_plot_id (`plot_id`),
  KEY idx_harvest_batch_status (`status`),
  KEY idx_harvest_batch_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='采收批次';

-- 溯源码：18 行（来源 db.js:traceCodes）
DROP TABLE IF EXISTS `bff_trace_code`;
CREATE TABLE `bff_trace_code` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `batch_id` BIGINT NULL COMMENT 'batchId',
  `batch_no` VARCHAR(64) NULL COMMENT 'batchNo',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `scan_count` BIGINT NULL COMMENT 'scanCount',
  `printed` TINYINT(1) NULL COMMENT 'printed',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `expire_at` DATETIME NULL COMMENT 'expireAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_trace_code_biz_id (`biz_id`),
  KEY idx_trace_code_batch_id (`batch_id`),
  KEY idx_trace_code_status (`status`),
  KEY idx_trace_code_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='溯源码';

-- 巡检：12 行（来源 db.js:inspections）
DROP TABLE IF EXISTS `bff_inspection`;
CREATE TABLE `bff_inspection` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `report_no` VARCHAR(64) NULL COMMENT 'reportNo',
  `batch_id` BIGINT NULL COMMENT 'batchId',
  `batch_no` VARCHAR(64) NULL COMMENT 'batchNo',
  `sample_name` VARCHAR(64) NULL COMMENT 'sampleName',
  `sample_source` VARCHAR(64) NULL COMMENT 'sampleSource',
  `inspect_items_json` TEXT NULL COMMENT 'inspectItems',
  `conclusion` VARCHAR(255) NULL COMMENT 'conclusion',
  `conclusion_name` VARCHAR(64) NULL COMMENT 'conclusionName',
  `inspector` VARCHAR(64) NULL COMMENT 'inspector',
  `lab` VARCHAR(64) NULL COMMENT 'lab',
  `inspected_at` DATETIME NULL COMMENT 'inspectedAt',
  `report_url` VARCHAR(64) NULL COMMENT 'reportUrl',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_inspection_biz_id (`biz_id`),
  KEY idx_inspection_batch_id (`batch_id`),
  KEY idx_inspection_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='巡检';

-- 商品：8 行（来源 db.js:goodsList）
DROP TABLE IF EXISTS `bff_goods`;
CREATE TABLE `bff_goods` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `category` VARCHAR(64) NULL COMMENT 'category',
  `category_name` VARCHAR(64) NULL COMMENT 'categoryName',
  `spec` VARCHAR(64) NULL COMMENT 'spec',
  `unit` VARCHAR(64) NULL COMMENT 'unit',
  `price` BIGINT NULL COMMENT 'price',
  `stock` BIGINT NULL COMMENT 'stock',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `sales_count` BIGINT NULL COMMENT 'salesCount',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_goods_biz_id (`biz_id`),
  KEY idx_goods_status (`status`),
  KEY idx_goods_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='商品';

-- 客户：8 行（来源 db.js:customers）
DROP TABLE IF EXISTS `bff_customer`;
CREATE TABLE `bff_customer` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `contact` VARCHAR(64) NULL COMMENT 'contact',
  `phone` VARCHAR(64) NULL COMMENT 'phone',
  `address` VARCHAR(255) NULL COMMENT 'address',
  `level` VARCHAR(64) NULL COMMENT 'level',
  `level_name` VARCHAR(64) NULL COMMENT 'levelName',
  `order_count` BIGINT NULL COMMENT 'orderCount',
  `total_amount` DECIMAL(18,6) NULL COMMENT 'totalAmount',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_customer_biz_id (`biz_id`),
  KEY idx_customer_status (`status`),
  KEY idx_customer_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户';

-- 订单：24 行（来源 db.js:orders）
DROP TABLE IF EXISTS `bff_order`;
CREATE TABLE `bff_order` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `order_no` VARCHAR(64) NULL COMMENT 'orderNo',
  `customer_id` BIGINT NULL COMMENT 'customerId',
  `customer_name` VARCHAR(64) NULL COMMENT 'customerName',
  `contact` VARCHAR(64) NULL COMMENT 'contact',
  `phone` VARCHAR(64) NULL COMMENT 'phone',
  `address` VARCHAR(255) NULL COMMENT 'address',
  `items_json` TEXT NULL COMMENT 'items',
  `total_amount` BIGINT NULL COMMENT 'totalAmount',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `pay_method` VARCHAR(64) NULL COMMENT 'payMethod',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `paid_at` DATETIME NULL COMMENT 'paidAt',
  `shipped_at` DATETIME NULL COMMENT 'shippedAt',
  `logistics_no` VARCHAR(64) NULL COMMENT 'logisticsNo',
  `remark` VARCHAR(255) NULL COMMENT 'remark',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_order_biz_id (`biz_id`),
  KEY idx_order_customer_id (`customer_id`),
  KEY idx_order_status (`status`),
  KEY idx_order_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='订单';

-- 角色：4 行（来源 db.js:roles）
DROP TABLE IF EXISTS `bff_role`;
CREATE TABLE `bff_role` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `code` VARCHAR(64) NULL COMMENT 'code',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `description` VARCHAR(255) NULL COMMENT 'description',
  `perms_json` TEXT NULL COMMENT 'perms',
  `data_scope` VARCHAR(64) NULL COMMENT 'dataScope',
  `user_count` BIGINT NULL COMMENT 'userCount',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_role_biz_id (`biz_id`),
  KEY idx_role_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色';

-- 用户：8 行（来源 db.js:users）
DROP TABLE IF EXISTS `bff_user`;
CREATE TABLE `bff_user` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `username` VARCHAR(64) NULL COMMENT 'username',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `phone` VARCHAR(64) NULL COMMENT 'phone',
  `email` VARCHAR(64) NULL COMMENT 'email',
  `role_code` VARCHAR(64) NULL COMMENT 'roleCode',
  `role_name` VARCHAR(64) NULL COMMENT 'roleName',
  `perms_json` TEXT NULL COMMENT 'perms',
  `plot_ids_json` TEXT NULL COMMENT 'plotIds',
  `password_hash_json` TEXT NULL COMMENT 'passwordHash',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `last_login_at` DATETIME NULL COMMENT 'lastLoginAt',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_user_biz_id (`biz_id`),
  KEY idx_user_status (`status`),
  KEY idx_user_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户';

-- 控制策略：8 行（来源 db.js:strategies）
DROP TABLE IF EXISTS `bff_strategy`;
CREATE TABLE `bff_strategy` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `strategy_no` VARCHAR(64) NULL COMMENT 'strategyNo',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `device_type` VARCHAR(64) NULL COMMENT 'deviceType',
  `metric` VARCHAR(64) NULL COMMENT 'metric',
  `metric_name` VARCHAR(64) NULL COMMENT 'metricName',
  `operator` VARCHAR(64) NULL COMMENT 'operator',
  `threshold` BIGINT NULL COMMENT 'threshold',
  `duration` BIGINT NULL COMMENT 'duration',
  `action` VARCHAR(64) NULL COMMENT 'action',
  `action_name` VARCHAR(64) NULL COMMENT 'actionName',
  `level` VARCHAR(64) NULL COMMENT 'level',
  `enabled` TINYINT(1) NULL COMMENT 'enabled',
  `priority` BIGINT NULL COMMENT 'priority',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `updated_at` DATETIME NULL COMMENT 'updatedAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_strategy_biz_id (`biz_id`),
  KEY idx_strategy_plot_id (`plot_id`),
  KEY idx_strategy_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='控制策略';

-- 控制日志：40 行（来源 db.js:controlLogs）
DROP TABLE IF EXISTS `bff_control_log`;
CREATE TABLE `bff_control_log` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `log_no` VARCHAR(64) NULL COMMENT 'logNo',
  `request_id` VARCHAR(64) NULL COMMENT 'requestId',
  `device_code` VARCHAR(64) NULL COMMENT 'deviceCode',
  `device_name` VARCHAR(64) NULL COMMENT 'deviceName',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `action` VARCHAR(64) NULL COMMENT 'action',
  `action_name` VARCHAR(64) NULL COMMENT 'actionName',
  `operator` VARCHAR(64) NULL COMMENT 'operator',
  `source` VARCHAR(64) NULL COMMENT 'source',
  `source_name` VARCHAR(64) NULL COMMENT 'sourceName',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `result` VARCHAR(255) NULL COMMENT 'result',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `finished_at` DATETIME NULL COMMENT 'finishedAt',
  `params_json` TEXT NULL COMMENT 'params（JSON 文本，下发时写入）',
  `remark` VARCHAR(255) NULL COMMENT 'remark（指令备注）',
  `device_type` VARCHAR(32) NULL COMMENT 'deviceType（下发时设备快照）',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId（下发时设备快照）',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_control_log_biz_id (`biz_id`),
  KEY idx_control_log_device_code (`device_code`),
  KEY idx_control_log_status (`status`),
  KEY idx_control_log_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='控制日志';

-- AI 诊断：12 行（来源 db.js:aiDiagnoses）
DROP TABLE IF EXISTS `bff_ai_diagnosis`;
CREATE TABLE `bff_ai_diagnosis` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `diagnosis_no` VARCHAR(64) NULL COMMENT 'diagnosisNo',
  `plot_id` VARCHAR(64) NULL COMMENT 'plotId',
  `plot_name` VARCHAR(64) NULL COMMENT 'plotName',
  `crop` VARCHAR(64) NULL COMMENT 'crop',
  `diagnosis_type` VARCHAR(64) NULL COMMENT 'diagnosisType',
  `diagnosis_type_name` VARCHAR(64) NULL COMMENT 'diagnosisTypeName',
  `image_url` VARCHAR(64) NULL COMMENT 'imageUrl',
  `conclusion` VARCHAR(255) NULL COMMENT 'conclusion',
  `advice` VARCHAR(255) NULL COMMENT 'advice',
  `confidence` DECIMAL(18,6) NULL COMMENT 'confidence',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `operator` VARCHAR(64) NULL COMMENT 'operator',
  `created_at` DATETIME NULL COMMENT 'createdAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_ai_diagnosis_biz_id (`biz_id`),
  KEY idx_ai_diagnosis_plot_id (`plot_id`),
  KEY idx_ai_diagnosis_status (`status`),
  KEY idx_ai_diagnosis_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 诊断';

-- 报表：6 行（来源 db.js:reports）
DROP TABLE IF EXISTS `bff_report`;
CREATE TABLE `bff_report` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `report_no` VARCHAR(64) NULL COMMENT 'reportNo',
  `name` VARCHAR(64) NULL COMMENT 'name',
  `type` VARCHAR(64) NULL COMMENT 'type',
  `type_name` VARCHAR(64) NULL COMMENT 'typeName',
  `period` VARCHAR(64) NULL COMMENT 'period',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `created_by` VARCHAR(64) NULL COMMENT 'createdBy',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_report_biz_id (`biz_id`),
  KEY idx_report_status (`status`),
  KEY idx_report_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='报表';

-- 开放平台应用：3 行（来源 db.js:openApps）
DROP TABLE IF EXISTS `bff_open_app`;
CREATE TABLE `bff_open_app` (
`id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BFF 自增主键',
`biz_id` VARCHAR(64) NOT NULL COMMENT '前端原 id（字符串形式）',
  `app_id` VARCHAR(64) NULL COMMENT 'appId',
  `app_name` VARCHAR(64) NULL COMMENT 'appName',
  `app_secret` VARCHAR(64) NULL COMMENT 'appSecret',
  `status` VARCHAR(64) NULL COMMENT 'status',
  `status_name` VARCHAR(64) NULL COMMENT 'statusName',
  `scopes_json` TEXT NULL COMMENT 'scopes',
  `created_at` DATETIME NULL COMMENT 'createdAt',
  `last_access_at` DATETIME NULL COMMENT 'lastAccessAt',
`create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
`update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY uk_open_app_biz_id (`biz_id`),
  KEY idx_open_app_status (`status`),
  KEY idx_open_app_created_at (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='开放平台应用';
